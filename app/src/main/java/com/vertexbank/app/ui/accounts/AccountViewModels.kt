package com.vertexbank.app.ui.accounts

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.vertexbank.app.R
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.UserEntity
import com.vertexbank.app.data.repository.AccountRepository
import com.vertexbank.app.data.repository.OpenAccountForm
import com.vertexbank.app.data.repository.TransactionRepository
import com.vertexbank.app.data.repository.UserRepository
import com.vertexbank.app.ui.common.BaseViewModel
import com.vertexbank.app.ui.transactions.Direction
import com.vertexbank.app.ui.transactions.TransactionItem
import com.vertexbank.app.ui.transactions.TransactionMapper
import com.vertexbank.app.util.BankOptions
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Validators

class AccountsViewModel(session: SessionManager, repository: AccountRepository) : ViewModel() {
    val accounts: LiveData<List<AccountEntity>> = repository.observeAccounts(session.userId)
}

enum class TxFilter { ALL, IN, OUT }

/**
 * Account details + statement. The account id comes from the navigation argument through
 * SavedStateHandle, and the chosen filter is stored there too so it survives rotation
 * and process death.
 */
class AccountDetailViewModel(
    private val state: SavedStateHandle,
    private val session: SessionManager,
    private val accountRepository: AccountRepository,
    transactionRepository: TransactionRepository
) : BaseViewModel() {

    val accountId: Long = state.get<Long>("accountId") ?: -1L

    val account: LiveData<AccountEntity?> = accountRepository.observeAccount(accountId)
    val filter: LiveData<TxFilter> = state.getLiveData("filter", TxFilter.ALL)

    /** Dropdown selections (-1 = not chosen yet, use the account's current values). */
    var typeIndex = -1
    var currencyIndex = -1

    private val _closed = MutableLiveData<Event<Unit>>()
    val closed: LiveData<Event<Unit>> = _closed

    val transactions: LiveData<List<TransactionItem>> = MediatorLiveData<List<TransactionItem>>().apply {
        val txSource = transactionRepository.observeForAccount(accountId)
        fun update() {
            val acc = account.value ?: return
            val items = TransactionMapper.map(
                txSource.value.orEmpty(), setOf(acc.accountId), mapOf(acc.accountId to acc)
            )
            value = when (filter.value ?: TxFilter.ALL) {
                TxFilter.ALL -> items
                TxFilter.IN -> items.filter { it.direction == Direction.IN }
                TxFilter.OUT -> items.filter { it.direction == Direction.OUT }
            }
        }
        addSource(txSource) { update() }
        addSource(account) { update() }
        addSource(filter) { update() }
    }

    fun setFilter(f: TxFilter) {
        state["filter"] = f
    }

    fun save() {
        val acc = account.value ?: return
        val type = BankOptions.ACCOUNT_TYPES.getOrNull(typeIndex) ?: acc.accountType
        val currency = BankOptions.CURRENCIES.getOrNull(currencyIndex) ?: acc.currency
        if (type == acc.accountType && currency == acc.currency) {
            showMessage("Nothing to update")
            return
        }
        launchWithLoading {
            handle(accountRepository.updateAccount(session.userId, accountId, type, currency))
        }
    }

    fun close() {
        launchWithLoading {
            if (handle(accountRepository.closeAccount(session.userId, accountId))) _closed.value = Event(Unit)
        }
    }
}

class OpenAccountViewModel(
    private val session: SessionManager,
    private val accountRepository: AccountRepository,
    userRepository: UserRepository
) : BaseViewModel() {

    /** Used to pre-fill the KYC form with what we already know about the customer. */
    val user: LiveData<UserEntity?> = userRepository.observeUser(session.userId)

    private val _opened = MutableLiveData<Event<Unit>>()
    val opened: LiveData<Event<Unit>> = _opened

    /** Dropdown selections live in the ViewModel so they survive rotation. */
    var typeIndex = 0
    var currencyIndex = 0
    var dob: String = ""

    fun submit(
        initialDeposit: String, fullName: String, phone: String,
        nationality: String, passport: String, idNumber: String, address: String,
        income: String, accepted: Boolean
    ) {
        val valid = validate(
            F_TYPE to if (typeIndex in BankOptions.ACCOUNT_TYPES.indices) null else R.string.error_select,
            F_CURRENCY to if (currencyIndex in BankOptions.CURRENCIES.indices) null else R.string.error_select,
            F_DEPOSIT to Validators.optionalAmount(initialDeposit),
            F_NAME to Validators.fullName(fullName),
            F_PHONE to Validators.phone(phone),
            F_DOB to dobError(dob),
            F_NATIONALITY to Validators.required(nationality),
            F_ID to Validators.idNumber(idNumber),
            F_ADDRESS to Validators.required(address),
            F_INCOME to Validators.amount(income, max = 10_000_000.0)
        )
        if (!valid) return
        if (!accepted) {
            showMessage("Please confirm that the information is correct")
            return
        }
        if (loading.value == true) return

        val form = OpenAccountForm(
            accountType = BankOptions.ACCOUNT_TYPES[typeIndex],
            currency = BankOptions.CURRENCIES[currencyIndex],
            initialDeposit = initialDeposit.toDoubleOrNull() ?: 0.0,
            fullName = fullName.trim(), phone = phone.trim(), dob = dob,
            nationality = nationality.trim(), passportNumber = passport.trim(),
            idNumber = idNumber.trim(), address = address.trim(),
            monthlyIncome = income.toDouble()
        )
        launchWithLoading {
            val result = accountRepository.openAccount(session.userId, form)
            if (handle(result)) _opened.value = Event(Unit)
        }
    }

    /** Customer must be at least 18 (dob is yyyy-MM-dd from the date picker). */
    private fun dobError(dob: String): Int? {
        if (dob.isBlank()) return R.string.error_required
        val year = dob.take(4).toIntOrNull() ?: return R.string.error_required
        val now = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        return if (now - year < 18) R.string.error_age else null
    }

    companion object {
        const val F_TYPE = "type"
        const val F_CURRENCY = "currency"
        const val F_DEPOSIT = "deposit"
        const val F_NAME = "name"
        const val F_PHONE = "phone"
        const val F_DOB = "dob"
        const val F_NATIONALITY = "nationality"
        const val F_ID = "id"
        const val F_ADDRESS = "address"
        const val F_INCOME = "income"
    }
}
