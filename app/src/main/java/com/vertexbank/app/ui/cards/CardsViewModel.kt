package com.vertexbank.app.ui.cards

import androidx.lifecycle.LiveData
import androidx.lifecycle.map
import androidx.lifecycle.viewModelScope
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.CardApplicationEntity
import com.vertexbank.app.data.local.entity.CardWithAccount
import com.vertexbank.app.data.repository.AccountRepository
import com.vertexbank.app.data.repository.CardRepository
import com.vertexbank.app.data.repository.UserRepository
import com.vertexbank.app.ui.common.BaseViewModel
import com.vertexbank.app.ui.common.combine
import com.vertexbank.app.util.BankOptions
import com.vertexbank.app.util.Format
import kotlinx.coroutines.launch

/** A pending application with a readable account label. */
data class ApplicationItem(val app: CardApplicationEntity, val accountLabel: String)

class CardsViewModel(
    private val session: SessionManager,
    private val cardRepository: CardRepository,
    accountRepository: AccountRepository,
    userRepository: UserRepository
) : BaseViewModel() {

    val isServerMode: Boolean get() = cardRepository.isServerMode

    val cards: LiveData<List<CardWithAccount>> = cardRepository.observeCards(session.userId)
    val accounts: LiveData<List<AccountEntity>> = accountRepository.observeAccounts(session.userId)
    val holderName: LiveData<String> = userRepository.observeUser(session.userId).map { it?.fullName?.uppercase() ?: "" }

    val pending: LiveData<List<ApplicationItem>> =
        combine(cardRepository.observePending(session.userId), accounts) { apps, accs ->
            val byId = accs.orEmpty().associateBy { it.accountId }
            apps.orEmpty().map { app ->
                val acc = byId[app.accountId]
                ApplicationItem(
                    app,
                    acc?.let { "${Format.accountType(it.accountType)} ${Format.maskedAccount(it.accountNumber)}" } ?: "Account"
                )
            }
        }

    /** Selections for the "Apply for a card" dialog, kept here so they survive rotation. */
    var applyAccountIndex = 0
    var applyTypeIndex = 0

    fun setFrozen(card: CardWithAccount, frozen: Boolean) {
        viewModelScope.launch { handle(cardRepository.setFrozen(session.userId, card.card.cardId, frozen)) }
    }

    fun apply() {
        val account = accounts.value.orEmpty().getOrNull(applyAccountIndex)
        val type = BankOptions.CARD_TYPES.getOrNull(applyTypeIndex)
        if (account == null || type == null) {
            showMessage("Please choose an account first")
            return
        }
        launchWithLoading { handle(cardRepository.apply(session.userId, account.accountId, type)) }
    }

    fun cancel(item: ApplicationItem) {
        launchWithLoading { handle(cardRepository.cancelApplication(session.userId, item.app)) }
    }

    fun approveOffline(item: ApplicationItem) {
        launchWithLoading { handle(cardRepository.approveOffline(item.app)) }
    }
}
