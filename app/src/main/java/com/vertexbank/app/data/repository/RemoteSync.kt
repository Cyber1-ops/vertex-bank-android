package com.vertexbank.app.data.repository

import androidx.room.withTransaction
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.notifications.TransferNotifier
import com.vertexbank.app.data.remote.BasicResponse
import com.vertexbank.app.data.remote.VertexApi
import com.vertexbank.app.data.remote.safeApiCall
import com.vertexbank.app.util.Outcome
import com.vertexbank.app.data.remote.SyncResponse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Helper used by every repository in SERVER mode:
 *  1. send the request to the web backend,
 *  2. on success download a fresh snapshot (/api/sync) and store it in Room.
 * The UI only ever observes Room, so it refreshes automatically (single source of truth).
 */
class RemoteSync(
    private val db: VertexDatabase,
    private val apiProvider: () -> VertexApi
) {

    suspend fun <T> call(block: suspend (VertexApi) -> T): Outcome<T> =
        safeApiCall { block(apiProvider()) }

    /** Performs a write request and refreshes the cache. Returns the server's message. */
    suspend fun action(userId: Long, block: suspend (VertexApi) -> BasicResponse): Outcome<String> =
        when (val result = call(block)) {
            is Outcome.Error -> result
            is Outcome.Success -> {
                if (!result.data.ok) {
                    Outcome.Error(result.data.message ?: "Request was rejected by the server.")
                } else {
                    pull(userId) // refresh local cache; a failed refresh is not fatal
                    Outcome.Success(result.data.message ?: "Done")
                }
            }
        }

    /** Downloads everything the user owns and replaces the user's rows in Room in one transaction. */
    suspend fun pull(userId: Long, notify: Boolean = true): Outcome<Unit> =
        when (val r = pullDetectingIncoming(userId)) {
            is Outcome.Success -> {
                // Login passes notify = false so old history does not pop up as "new".
                if (notify && r.data.isNotEmpty()) TransferNotifier.publish(r.data)
                Outcome.Success(Unit)
            }
            is Outcome.Error -> r
        }

    /**
     * Same as [pull], and also returns the transfers that arrived from OTHER customers since the
     * last sync (transactions not yet stored on the phone). Used for "money received" notifications.
     */
    suspend fun pullDetectingIncoming(userId: Long): Outcome<List<IncomingTransfer>> {
        val result = call { it.sync() }
        if (result is Outcome.Error) return result
        val data = (result as Outcome.Success).data
        if (!data.ok || data.user == null) return Outcome.Error(data.message ?: "Sync failed")

        // One sync at a time: two parallel syncs could report the same transfer twice.
        return syncLock.withLock { store(userId, data) }
    }

    private suspend fun store(userId: Long, data: SyncResponse): Outcome<List<IncomingTransfer>> {
        val knownIds = db.transactionDao().idsForUser(userId).toSet()
        val myAccounts = data.accounts.associateBy { it.accountId }
        val incoming = data.transactions
            .filter { tx ->
                tx.transactionId !in knownIds &&
                    tx.transactionType == "TRANSFER" &&
                    tx.toAccountId != null && tx.toAccountId in myAccounts &&
                    (tx.fromAccountId == null || tx.fromAccountId !in myAccounts)
            }
            .map { tx ->
                IncomingTransfer(
                    transactionId = tx.transactionId,
                    amount = tx.amount,
                    currency = myAccounts[tx.toAccountId]?.currency ?: "AED",
                    fromName = tx.fromName?.takeIf { it.isNotBlank() } ?: "another Vertex customer",
                    description = tx.description
                )
            }

        db.withTransaction {
            data.user?.let { db.userDao().upsert(it.toEntity()) }

            val accounts = data.accounts.map { it.toEntity() }
            db.accountDao().upsertAll(accounts)
            db.accountDao().deleteForUserExcept(userId, accounts.map { it.accountId })

            val cards = data.cards.map { it.toEntity() }
            db.cardDao().upsertAll(cards)
            db.cardDao().deleteForUserExcept(userId, cards.map { it.cardId })

            val apps = data.applications.map { it.toEntity() }
            db.cardDao().upsertApplications(apps)
            db.cardDao().deleteApplicationsForUserExcept(userId, apps.map { it.applicationId })

            val beneficiaries = data.beneficiaries.map { it.toEntity() }
            db.beneficiaryDao().upsertAll(beneficiaries)
            db.beneficiaryDao().deleteForUserExcept(userId, beneficiaries.map { it.beneficiaryId })

            val transactions = data.transactions.map { it.toEntity() }
            db.transactionDao().upsertAll(transactions)
            db.transactionDao().deleteForUserExcept(userId, transactions.map { it.transactionId })
        }
        return Outcome.Success(incoming)
    }
}

/** A transfer received from another customer, shown as a notification. */
data class IncomingTransfer(
    val transactionId: Long,
    val amount: Double,
    val currency: String,
    val fromName: String,
    val description: String?
)

/** Shared by every RemoteSync instance (repositories create their own instance). */
private val syncLock = Mutex()
