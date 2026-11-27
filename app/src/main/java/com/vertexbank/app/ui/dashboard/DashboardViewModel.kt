package com.vertexbank.app.ui.dashboard

import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import androidx.lifecycle.ViewModel
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.data.local.entity.UserEntity
import com.vertexbank.app.data.repository.AccountRepository
import com.vertexbank.app.data.repository.TransactionRepository
import com.vertexbank.app.data.repository.UserRepository
import com.vertexbank.app.ui.common.combine
import com.vertexbank.app.ui.transactions.TransactionItem
import com.vertexbank.app.ui.transactions.TransactionMapper
import com.vertexbank.app.util.Dates
import com.vertexbank.app.util.Format
import java.util.Calendar

/** Everything the dashboard shows, already formatted for display. */
data class BalanceSummary(
    val total: String,
    val otherCurrencies: String,
    val accountCount: Int,
    val income: String,
    val expenses: String
)

class DashboardViewModel(
    private val session: SessionManager,
    userRepository: UserRepository,
    accountRepository: AccountRepository,
    transactionRepository: TransactionRepository
) : ViewModel() {

    private val userId = session.userId

    val user: LiveData<UserEntity?> = userRepository.observeUser(userId)
    val accounts: LiveData<List<AccountEntity>> = accountRepository.observeAccounts(userId)
    private val transactions: LiveData<List<TransactionEntity>> =
        transactionRepository.observeRecent(userId, limit = 200)

    val isServerMode: Boolean get() = session.serverMode

    /** Totals per currency + this month's income/expenses in the main currency. */
    val summary: LiveData<BalanceSummary> = combine(accounts, transactions) { accs, txs ->
        buildSummary(accs.orEmpty(), txs.orEmpty())
    }

    /** Latest 6 transactions for the "Recent activity" list. */
    val recent: LiveData<List<TransactionItem>> = combine(accounts, transactions) { accs, txs ->
        val list = accs.orEmpty()
        TransactionMapper.map(
            txs.orEmpty().take(6),
            list.map { it.accountId }.toSet(),
            list.associateBy { it.accountId }
        )
    }

    val greeting: String
        get() = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning,"
            in 12..17 -> "Good afternoon,"
            else -> "Good evening,"
        }

    val firstName: LiveData<String> = user.map { it?.fullName?.substringBefore(' ')?.ifBlank { null } ?: it?.username ?: "" }

    private fun buildSummary(accs: List<AccountEntity>, txs: List<TransactionEntity>): BalanceSummary {
        val byCurrency = accs.groupBy { it.currency }.mapValues { (_, l) -> l.sumOf { it.balance } }
        // Main currency = the one holding the most accounts (AED for the demo user).
        val main = accs.groupingBy { it.currency }.eachCount().maxByOrNull { it.value }?.key ?: "AED"
        val others = byCurrency.filterKeys { it != main }
            .map { (cur, sum) -> "+ " + Format.money(sum, cur) }
            .joinToString("   ")

        val mine = accs.associateBy { it.accountId }
        val (from, to) = Dates.currentMonthRange()
        var income = 0.0
        var expenses = 0.0
        txs.filter { it.timestamp in from until to }.forEach { tx ->
            val fromAcc = tx.fromAccountId?.let { mine[it] }
            val toAcc = tx.toAccountId?.let { mine[it] }
            when {
                toAcc != null && fromAcc == null && toAcc.currency == main -> income += tx.amount
                fromAcc != null && toAcc == null && fromAcc.currency == main -> expenses += tx.amount
            }
        }
        return BalanceSummary(
            total = Format.money(byCurrency[main] ?: 0.0, main),
            otherCurrencies = others,
            accountCount = accs.size,
            income = Format.money(income, main),
            expenses = Format.money(expenses, main)
        )
    }
}
