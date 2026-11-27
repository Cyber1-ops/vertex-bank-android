package com.vertexbank.app.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.local.entity.CardApplicationEntity
import com.vertexbank.app.data.local.entity.CardEntity
import com.vertexbank.app.data.local.entity.CardWithAccount
import com.vertexbank.app.util.Dates
import com.vertexbank.app.util.Generators
import com.vertexbank.app.util.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cards and card applications (apply, freeze/unfreeze, cancel). */
class CardRepository(
    private val db: VertexDatabase,
    private val session: SessionManager,
    private val remote: RemoteSync
) {
    private val dao = db.cardDao()

    val isServerMode: Boolean get() = session.serverMode

    fun observeCards(userId: Long): LiveData<List<CardWithAccount>> = dao.observeForUser(userId)
    fun observePending(userId: Long): LiveData<List<CardApplicationEntity>> = dao.observePendingApplications(userId)

    suspend fun apply(userId: Long, accountId: Long, cardType: String): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) { it.cards("apply", accountId = accountId, cardType = cardType) }
        }
        return withContext(Dispatchers.IO) {
            val account = db.accountDao().getById(accountId)
            when {
                account == null || account.userId != userId -> Outcome.Error("Please choose one of your accounts")
                dao.countPending(userId, accountId, cardType) > 0 ->
                    Outcome.Error("You already have a pending $cardType card application for this account")
                else -> {
                    dao.insertApplication(CardApplicationEntity(userId = userId, accountId = accountId, cardType = cardType))
                    Outcome.Success("Application submitted. It is now pending review.")
                }
            }
        }
    }

    suspend fun setFrozen(userId: Long, cardId: Long, frozen: Boolean): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) { it.cards(if (frozen) "block" else "activate", cardId = cardId) }
        }
        return withContext(Dispatchers.IO) {
            dao.setStatus(cardId, if (frozen) "BLOCKED" else "ACTIVE")
            Outcome.Success(if (frozen) "Card frozen" else "Card unfrozen")
        }
    }

    suspend fun cancelApplication(userId: Long, app: CardApplicationEntity): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) { it.cards("cancel", applicationId = app.applicationId) }
        }
        return withContext(Dispatchers.IO) {
            dao.deleteApplication(app)
            Outcome.Success("Application cancelled")
        }
    }

    /**
     * Offline mode only: performs the step that a bank admin does in the web admin panel
     * (CardDBUtil.issueCard) so the full card flow can be demonstrated without a server.
     */
    suspend fun approveOffline(app: CardApplicationEntity): Outcome<String> = withContext(Dispatchers.IO) {
        db.withTransaction {
            var number = Generators.cardNumber()
            while (dao.countByNumber(number) > 0) number = Generators.cardNumber()
            dao.insert(
                CardEntity(
                    accountId = app.accountId, cardNumber = number, cardType = app.cardType,
                    expiryDate = Dates.expiryInYears(3), cvv = Generators.cvv()
                )
            )
            dao.updateApplication(app.copy(status = "APPROVED", processedAt = System.currentTimeMillis()))
            Outcome.Success("Your ${app.cardType.lowercase()} card has been issued")
        }
    }

    suspend fun refresh(userId: Long): Outcome<Unit> =
        if (session.serverMode) remote.pull(userId) else Outcome.Success(Unit)
}
