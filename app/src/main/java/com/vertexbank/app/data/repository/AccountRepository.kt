package com.vertexbank.app.data.repository

import androidx.lifecycle.LiveData
import androidx.room.withTransaction
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.util.Generators
import com.vertexbank.app.util.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Data needed to open an account (same fields as the web OpenAccount form / KYC). */
data class OpenAccountForm(
    val accountType: String,
    val currency: String,
    val initialDeposit: Double,
    val fullName: String,
    val phone: String,
    val dob: String,
    val nationality: String,
    val passportNumber: String,
    val idNumber: String,
    val address: String,
    val monthlyIncome: Double
)

/** Bank accounts: Create (open), Read, Update (type/currency) and Delete (close). */
class AccountRepository(
    private val db: VertexDatabase,
    private val session: SessionManager,
    private val remote: RemoteSync
) {
    private val accountDao = db.accountDao()

    fun observeAccounts(userId: Long): LiveData<List<AccountEntity>> = accountDao.observeActive(userId)
    fun observeAccount(accountId: Long): LiveData<AccountEntity?> = accountDao.observe(accountId)

    suspend fun refresh(userId: Long): Outcome<Unit> =
        if (session.serverMode) remote.pull(userId) else Outcome.Success(Unit)

    suspend fun openAccount(userId: Long, form: OpenAccountForm): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) {
                it.openAccount(
                    form.accountType, form.currency, form.initialDeposit.toString(), form.fullName,
                    form.phone, form.dob, form.nationality, form.passportNumber, form.idNumber,
                    form.address, form.monthlyIncome.toString()
                )
            }
        }
        return withContext(Dispatchers.IO) {
            db.withTransaction {
                val user = db.userDao().getById(userId) ?: return@withTransaction Outcome.Error("User not found")
                // The web app stores KYC data on the user row when the first account is opened.
                db.userDao().update(
                    user.copy(
                        fullName = form.fullName, phone = form.phone, dob = form.dob,
                        nationality = form.nationality, passportNumber = form.passportNumber,
                        idNumber = form.idNumber, address = form.address, monthlyIncome = form.monthlyIncome
                    )
                )
                var number = Generators.accountNumber()
                while (accountDao.countByNumber(number) > 0) number = Generators.accountNumber()

                val accountId = accountDao.insert(
                    AccountEntity(
                        accountNumber = number, userId = userId, accountType = form.accountType,
                        balance = form.initialDeposit, currency = form.currency
                    )
                )
                if (form.initialDeposit > 0) {
                    db.transactionDao().insert(
                        TransactionEntity(
                            fromAccountId = null, toAccountId = accountId, amount = form.initialDeposit,
                            transactionType = "DEPOSIT", description = "Initial deposit"
                        )
                    )
                }
                Outcome.Success("Account $number opened successfully")
            }
        }
    }

    suspend fun updateAccount(userId: Long, accountId: Long, type: String, currency: String): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) { it.accounts("update", accountId, type, currency) }
        }
        return withContext(Dispatchers.IO) {
            val account = accountDao.getById(accountId)
            when {
                account == null || account.userId != userId -> Outcome.Error("Account not found")
                account.currency != currency && account.balance > 0.0 ->
                    Outcome.Error("Currency can only be changed when the balance is zero")
                else -> {
                    accountDao.update(account.copy(accountType = type, currency = currency))
                    Outcome.Success("Account updated")
                }
            }
        }
    }

    /** Closing (deleting) is only allowed with a zero balance, like a real bank. */
    suspend fun closeAccount(userId: Long, accountId: Long): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) { it.accounts("close", accountId) }
        }
        return withContext(Dispatchers.IO) {
            val account = accountDao.getById(accountId)
            when {
                account == null || account.userId != userId -> Outcome.Error("Account not found")
                account.balance > 0.0 -> Outcome.Error("Move the remaining balance before closing this account")
                else -> {
                    accountDao.delete(account) // cascades to its cards and card applications
                    Outcome.Success("Account closed")
                }
            }
        }
    }
}
