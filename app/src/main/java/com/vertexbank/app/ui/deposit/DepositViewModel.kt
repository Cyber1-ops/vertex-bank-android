package com.vertexbank.app.ui.deposit

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import com.vertexbank.app.R
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.repository.AccountRepository
import com.vertexbank.app.data.repository.DepositMethod
import com.vertexbank.app.data.repository.TransactionRepository
import com.vertexbank.app.ui.common.BaseViewModel
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Validators

class DepositViewModel(
    private val state: SavedStateHandle,
    private val session: SessionManager,
    accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository
) : BaseViewModel() {

    val accounts: LiveData<List<AccountEntity>> = accountRepository.observeAccounts(session.userId)
    val method: LiveData<DepositMethod> = state.getLiveData(KEY_METHOD, DepositMethod.CARD)

    /** Pre-selected from the navigation argument (deposit opened from an account screen). */
    var accountId: Long
        get() = state.get<Long>(KEY_ACCOUNT) ?: state.get<Long>(ARG_ACCOUNT) ?: -1L
        set(v) { state[KEY_ACCOUNT] = v }

    private val _done = MutableLiveData<Event<Unit>>()
    val done: LiveData<Event<Unit>> = _done

    fun setMethod(m: DepositMethod) {
        state[KEY_METHOD] = m
        clearError(F_EXTRA)
    }

    fun deposit(amount: String, extra: String) {
        val m = method.value ?: DepositMethod.CARD
        val valid = validate(
            F_ACCOUNT to if (accounts.value.orEmpty().none { it.accountId == accountId }) R.string.error_select else null,
            F_AMOUNT to Validators.amount(amount, max = 100_000.0),
            F_EXTRA to when (m) {
                DepositMethod.CARD -> if (Regex("^\\d{16}$").matches(extra.replace(" ", ""))) null else R.string.error_card_number
                DepositMethod.ATM -> Validators.required(extra)
                DepositMethod.PAYPAL -> Validators.email(extra)
            }
        )
        if (!valid || loading.value == true) return
        launchWithLoading {
            val result = transactionRepository.deposit(
                session.userId, accountId, m, amount.trim().toDouble(),
                extra.trim().takeIf { m != DepositMethod.CARD }
            )
            if (handle(result)) _done.value = Event(Unit)
        }
    }

    companion object {
        const val ARG_ACCOUNT = "accountId"
        private const val KEY_ACCOUNT = "selected_account"
        private const val KEY_METHOD = "method"
        const val F_ACCOUNT = "account"
        const val F_AMOUNT = "amount"
        const val F_EXTRA = "extra"
    }
}
