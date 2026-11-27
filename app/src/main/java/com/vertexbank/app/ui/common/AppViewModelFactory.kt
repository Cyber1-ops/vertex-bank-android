package com.vertexbank.app.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.ui.accounts.AccountDetailViewModel
import com.vertexbank.app.ui.accounts.AccountsViewModel
import com.vertexbank.app.ui.accounts.OpenAccountViewModel
import com.vertexbank.app.ui.auth.LoginViewModel
import com.vertexbank.app.ui.auth.SignupViewModel
import com.vertexbank.app.ui.beneficiaries.BeneficiariesViewModel
import com.vertexbank.app.ui.beneficiaries.BeneficiaryEditViewModel
import com.vertexbank.app.ui.cards.CardsViewModel
import com.vertexbank.app.ui.dashboard.DashboardViewModel
import com.vertexbank.app.ui.deposit.DepositViewModel
import com.vertexbank.app.ui.main.MainViewModel
import com.vertexbank.app.ui.profile.MoreViewModel
import com.vertexbank.app.ui.profile.ProfileViewModel
import com.vertexbank.app.ui.profile.SettingsViewModel
import com.vertexbank.app.ui.transfer.TransferViewModel

/**
 * One factory for every ViewModel: it passes the repositories from ServiceLocator and,
 * when needed, a SavedStateHandle (contains the navigation arguments and survives
 * process death).
 */
object AppViewModelFactory : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val s = ServiceLocator
        val session = s.session
        val vm: ViewModel = when (modelClass) {
            LoginViewModel::class.java -> LoginViewModel(session)
            SignupViewModel::class.java -> SignupViewModel()
            MainViewModel::class.java -> MainViewModel(session, s.authRepository(), s.accountRepository())
            DashboardViewModel::class.java ->
                DashboardViewModel(session, s.userRepository(), s.accountRepository(), s.transactionRepository())
            AccountsViewModel::class.java -> AccountsViewModel(session, s.accountRepository())
            AccountDetailViewModel::class.java -> AccountDetailViewModel(
                extras.createSavedStateHandle(), session, s.accountRepository(), s.transactionRepository()
            )
            OpenAccountViewModel::class.java -> OpenAccountViewModel(session, s.accountRepository(), s.userRepository())
            TransferViewModel::class.java -> TransferViewModel(
                extras.createSavedStateHandle(), session, s.accountRepository(),
                s.beneficiaryRepository(), s.transactionRepository()
            )
            DepositViewModel::class.java -> DepositViewModel(
                extras.createSavedStateHandle(), session, s.accountRepository(), s.transactionRepository()
            )
            BeneficiariesViewModel::class.java -> BeneficiariesViewModel(session, s.beneficiaryRepository())
            BeneficiaryEditViewModel::class.java ->
                BeneficiaryEditViewModel(extras.createSavedStateHandle(), session, s.beneficiaryRepository())
            CardsViewModel::class.java ->
                CardsViewModel(session, s.cardRepository(), s.accountRepository(), s.userRepository())
            MoreViewModel::class.java -> MoreViewModel(session, s.userRepository())
            ProfileViewModel::class.java -> ProfileViewModel(session, s.userRepository())
            SettingsViewModel::class.java -> SettingsViewModel(session)
            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
        return vm as T
    }
}
