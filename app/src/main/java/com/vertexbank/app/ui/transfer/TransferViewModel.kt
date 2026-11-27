package com.vertexbank.app.ui.transfer

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import com.vertexbank.app.R
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.data.repository.AccountRepository
import com.vertexbank.app.data.repository.BeneficiaryRepository
import com.vertexbank.app.data.repository.TransactionRepository
import com.vertexbank.app.data.repository.TransferRequest
import com.vertexbank.app.data.repository.TransferType
import com.vertexbank.app.ui.common.BaseViewModel
import com.vertexbank.app.ui.common.combine
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Format
import com.vertexbank.app.util.Validators

/** A validated transfer waiting for the user's confirmation. */
data class PendingTransfer(val request: TransferRequest, val summary: String)

class TransferViewModel(
    private val state: SavedStateHandle,
    private val session: SessionManager,
    accountRepository: AccountRepository,
    beneficiaryRepository: BeneficiaryRepository,
    private val transactionRepository: TransactionRepository
) : BaseViewModel() {

    val accounts: LiveData<List<AccountEntity>> = accountRepository.observeAccounts(session.userId)
    val beneficiaries: LiveData<List<BeneficiaryEntity>> = beneficiaryRepository.observeBeneficiaries(session.userId)

    /** Transfer type. Opening the screen from a beneficiary pre-selects BENEFICIARY. */
    val type: LiveData<TransferType> = state.getLiveData(
        KEY_TYPE,
        if ((state.get<Long>(ARG_BENEFICIARY) ?: -1L) > 0) TransferType.BENEFICIARY else TransferType.OWN_ACCOUNT
    )

    private val fromId: LiveData<Long> = state.getLiveData(KEY_FROM, -1L)
    var toOwnId: Long
        get() = state.get<Long>(KEY_TO_OWN) ?: -1L
        set(v) { state[KEY_TO_OWN] = v }
    var beneficiaryId: Long
        get() = state.get<Long>(KEY_BEN) ?: state.get<Long>(ARG_BENEFICIARY) ?: -1L
        set(v) { state[KEY_BEN] = v }

    /** Currently selected source account (used to show the available balance). */
    val fromAccount: LiveData<AccountEntity?> = combine(accounts, fromId) { list, id ->
        list?.firstOrNull { it.accountId == id }
    }

    private val _confirm = MutableLiveData<Event<PendingTransfer>>()
    val confirm: LiveData<Event<PendingTransfer>> = _confirm

    private val _done = MutableLiveData<Event<Unit>>()
    val done: LiveData<Event<Unit>> = _done

    fun setType(t: TransferType) { state[KEY_TYPE] = t }
    fun setFrom(id: Long) { state[KEY_FROM] = id; clearError(F_FROM) }
    fun fromIdValue(): Long = fromId.value ?: -1L

    fun review(accountNumber: String, recipientName: String, amountText: String, description: String) {
        val accs = accounts.value.orEmpty()
        val from = accs.firstOrNull { it.accountId == fromIdValue() }
        val t = type.value ?: TransferType.OWN_ACCOUNT
        val amountError = Validators.amount(amountText) ?: run {
            if (from != null && amountText.toDouble() > from.balance) R.string.error_insufficient else null
        }

        val valid = validate(
            F_FROM to if (from == null) R.string.error_select else null,
            F_TO_OWN to if (t == TransferType.OWN_ACCOUNT) when {
                accs.none { it.accountId == toOwnId } -> R.string.error_select
                toOwnId == fromIdValue() -> R.string.error_same_account
                else -> null
            } else null,
            F_BEN to if (t == TransferType.BENEFICIARY && beneficiaries.value.orEmpty().none { it.beneficiaryId == beneficiaryId })
                R.string.error_select else null,
            F_ACCOUNT to if (t == TransferType.OTHER_BANK) Validators.accountNumber(accountNumber) else null,
            F_NAME to if (t == TransferType.OTHER_BANK) Validators.fullName(recipientName) else null,
            F_AMOUNT to amountError,
            F_DESC to if (description.length > 100) R.string.error_too_long else null
        )
        if (!valid || from == null) return

        val amount = amountText.trim().toDouble()
        val to: String = when (t) {
            TransferType.OWN_ACCOUNT -> accs.first { it.accountId == toOwnId }
                .let { "${Format.accountType(it.accountType)} ${Format.maskedAccount(it.accountNumber)}" }
            TransferType.BENEFICIARY -> beneficiaries.value.orEmpty().first { it.beneficiaryId == beneficiaryId }
                .let { "${it.beneficiaryName} (${Format.maskedAccount(it.accountNumber)})" }
            TransferType.OTHER_BANK -> "${recipientName.trim()} (${Format.maskedAccount(accountNumber.trim())})"
        }
        val request = TransferRequest(
            type = t,
            fromAccountId = from.accountId,
            amount = amount,
            description = description.trim(),
            toOwnAccountId = toOwnId.takeIf { t == TransferType.OWN_ACCOUNT },
            beneficiaryId = beneficiaryId.takeIf { t == TransferType.BENEFICIARY },
            recipientAccountNumber = accountNumber.trim().takeIf { t == TransferType.OTHER_BANK },
            recipientName = recipientName.trim().takeIf { t == TransferType.OTHER_BANK }
        )
        val summary = "Send ${Format.money(amount, from.currency)}\n" +
            "From: ${Format.accountType(from.accountType)} ${Format.maskedAccount(from.accountNumber)}\n" +
            "To: $to" + if (request.description.isNotEmpty()) "\nNote: ${request.description}" else ""
        _confirm.value = Event(PendingTransfer(request, summary))
    }

    fun execute(request: TransferRequest) {
        if (loading.value == true) return
        launchWithLoading {
            if (handle(transactionRepository.transfer(session.userId, request))) _done.value = Event(Unit)
        }
    }

    companion object {
        const val ARG_BENEFICIARY = "beneficiaryId"
        private const val KEY_TYPE = "type"
        private const val KEY_FROM = "from"
        private const val KEY_TO_OWN = "to_own"
        private const val KEY_BEN = "ben"

        const val F_FROM = "from"
        const val F_TO_OWN = "to_own"
        const val F_BEN = "ben"
        const val F_ACCOUNT = "account"
        const val F_NAME = "name"
        const val F_AMOUNT = "amount"
        const val F_DESC = "desc"
    }
}
