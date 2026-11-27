package com.vertexbank.app.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.util.Format
import com.vertexbank.app.util.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Transfer types, identical to the web TransferServlet. */
enum class TransferType { OWN_ACCOUNT, BENEFICIARY, OTHER_BANK }

/** Deposit methods, identical to the web DepositServlet. */
enum class DepositMethod(val value: String) { CARD("card"), ATM("atm"), PAYPAL("paypal") }

data class TransferRequest(
    val type: TransferType,
    val fromAccountId: Long,
    val amount: Double,
    val description: String,
    val toOwnAccountId: Long? = null,
    val beneficiaryId: Long? = null,
    val recipientAccountNumber: String? = null,
    val recipientName: String? = null
)

/** Money movement (transfers, deposits) and transaction history. */
class TransactionRepository(
    private val db: VertexDatabase,
    private val session: SessionManager,
    private val remote: RemoteSync
) {
    private val txDao = db.transactionDao()
    private val accountDao = db.accountDao()

    fun observeRecent(userId: Long, limit: Int = 20): LiveData<List<TransactionEntity>> =
        txDao.observeForUser(userId, limit)

    fun observeForAccount(accountId: Long): LiveData<List<TransactionEntity>> =
        txDao.observeForAccount(accountId)


    suspend fun transfer(userId: Long, req: TransferRequest): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) {
                it.transfer(
                    req.type.name, req.fromAccountId, req.amount.toString(), req.description,
                    req.toOwnAccountId, req.beneficiaryId, req.recipientAccountNumber, req.recipientName
                )
            }
        }
        return withContext(Dispatchers.IO) {
            // Everything inside withTransaction is atomic: either all rows change or none.
            db.withTransaction {
                val from = accountDao.getById(req.fromAccountId)
                if (from == null || from.userId != userId || from.status != "ACTIVE") {
                    return@withTransaction Outcome.Error("Please select a valid source account")
                }

                val target: AccountEntity? = when (req.type) {
                    TransferType.OWN_ACCOUNT -> req.toOwnAccountId?.let { accountDao.getById(it) }
                        ?.takeIf { it.userId == userId }
                    TransferType.BENEFICIARY -> req.beneficiaryId
                        ?.let { db.beneficiaryDao().getById(it) }
                        ?.takeIf { it.userId == userId }
                        ?.let { accountDao.findByNumber(it.accountNumber) }
                    TransferType.OTHER_BANK -> req.recipientAccountNumber?.let { accountDao.findByNumber(it.trim()) }
                }

                when {
                    target == null || target.status != "ACTIVE" ->
                        Outcome.Error("Recipient account was not found at Vertex Bank")
                    target.accountId == from.accountId ->
                        Outcome.Error("Source and destination accounts must be different")
                    target.currency != from.currency ->
                        Outcome.Error("Cross-currency transfers are not supported (${from.currency} to ${target.currency})")
                    accountDao.debit(from.accountId, req.amount) == 0 ->
                        Outcome.Error("Insufficient balance")
                    else -> {
                        accountDao.credit(target.accountId, req.amount)
                        val note = buildString {
                            append(req.description.ifBlank { "Transfer" })
                            if (req.type == TransferType.OTHER_BANK && !req.recipientName.isNullOrBlank()) {
                                append(" - To: ").append(req.recipientName.trim())
                            }
                        }
                        txDao.insert(
                            TransactionEntity(
                                fromAccountId = from.accountId, toAccountId = target.accountId,
                                amount = req.amount, transactionType = "TRANSFER", description = note
                            )
                        )
                        Outcome.Success("Transfer of ${Format.money(req.amount, from.currency)} completed successfully!")
                    }
                }
            }
        }
    }

    suspend fun deposit(
        userId: Long, accountId: Long, method: DepositMethod, amount: Double, extra: String?
    ): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) {
                it.deposit(
                    accountId, method.value, amount.toString(),
                    atmLocation = extra.takeIf { method == DepositMethod.ATM },
                    paypalEmail = extra.takeIf { method == DepositMethod.PAYPAL }
                )
            }
        }
        val description = when (method) {
            DepositMethod.CARD -> "Deposit via Card Payment"
            DepositMethod.ATM -> "Deposit via ATM at ${extra?.ifBlank { null } ?: "ATM Location"}"
            DepositMethod.PAYPAL -> "Deposit via PayPal from ${extra?.ifBlank { null } ?: "PayPal Account"}"
        }
        return withContext(Dispatchers.IO) {
            db.withTransaction {
                val account = accountDao.getById(accountId)
                if (account == null || account.userId != userId || account.status != "ACTIVE") {
                    return@withTransaction Outcome.Error("Account not found")
                }
                accountDao.credit(accountId, amount)
                txDao.insert(
                    TransactionEntity(
                        fromAccountId = null, toAccountId = accountId, amount = amount,
                        transactionType = "DEPOSIT", description = description
                    )
                )
                Outcome.Success("Deposit of ${Format.money(amount, account.currency)} completed successfully!")
            }
        }
    }
}
