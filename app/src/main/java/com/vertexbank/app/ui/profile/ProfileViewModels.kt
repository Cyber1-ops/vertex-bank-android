package com.vertexbank.app.ui.profile

import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.vertexbank.app.R
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.entity.UserEntity
import com.vertexbank.app.data.repository.UserRepository
import com.vertexbank.app.ui.common.BaseViewModel
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Validators

class MoreViewModel(session: SessionManager, userRepository: UserRepository) : ViewModel() {
    val user: LiveData<UserEntity?> = userRepository.observeUser(session.userId)
}

class ProfileViewModel(
    private val session: SessionManager,
    private val repository: UserRepository
) : BaseViewModel() {

    val user: LiveData<UserEntity?> = repository.observeUser(session.userId)

    private val _passwordChanged = MutableLiveData<Event<Unit>>()
    val passwordChanged: LiveData<Event<Unit>> = _passwordChanged

    fun saveContact(fullName: String, email: String, phone: String, address: String) {
        val valid = validate(
            F_NAME to Validators.fullName(fullName),
            F_EMAIL to Validators.email(email),
            F_PHONE to Validators.phone(phone),
            F_ADDRESS to if (address.length > 120) R.string.error_too_long else null
        )
        if (!valid || loading.value == true) return
        launchWithLoading {
            handle(repository.updateContact(session.userId, fullName.trim(), email.trim(), phone.trim(), address.trim()))
        }
    }

    fun changePassword(current: String, new: String, confirm: String) {
        val valid = validate(
            F_CURRENT to Validators.required(current),
            F_NEW to (Validators.password(new) ?: if (new == current) R.string.error_password_same else null),
            F_CONFIRM to if (confirm != new) R.string.error_password_match else null
        )
        if (!valid || loading.value == true) return
        launchWithLoading {
            if (handle(repository.changePassword(session.userId, current, new))) _passwordChanged.value = Event(Unit)
        }
    }

    companion object {
        const val F_NAME = "name"
        const val F_EMAIL = "email"
        const val F_PHONE = "phone"
        const val F_ADDRESS = "address"
        const val F_CURRENT = "current"
        const val F_NEW = "new"
        const val F_CONFIRM = "confirm"
    }
}

class SettingsViewModel(private val session: SessionManager) : ViewModel() {
    val themeMode: Int get() = session.themeMode
    val isServerMode: Boolean get() = session.serverMode
    val serverUrl: String get() = session.serverUrl

    /** Saves and applies Light / Dark / System theme (Activities are recreated automatically). */
    fun setTheme(mode: Int) {
        if (mode == session.themeMode) return
        session.themeMode = mode
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
