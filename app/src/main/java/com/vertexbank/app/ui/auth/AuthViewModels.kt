package com.vertexbank.app.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.repository.AuthRepository
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.ui.common.BaseViewModel
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Outcome
import com.vertexbank.app.util.Validators

class LoginViewModel(
    private val session: SessionManager,
    /** A provider, because switching offline/server mode creates a new repository + database. */
    private val repository: () -> AuthRepository = { ServiceLocator.authRepository() }
) : BaseViewModel() {

    private val _loggedIn = MutableLiveData<Event<Unit>>()
    val loggedIn: LiveData<Event<Unit>> = _loggedIn

    private val _serverMode = MutableLiveData(session.serverMode)
    val serverMode: LiveData<Boolean> = _serverMode

    val serverUrl: String get() = session.serverUrl

    fun login(email: String, password: String) {
        val valid = validate(
            FIELD_EMAIL to Validators.email(email),
            FIELD_PASSWORD to Validators.required(password)
        )
        if (!valid || loading.value == true) return

        launchWithLoading {
            when (val result = repository().login(email, password)) {
                is Outcome.Success -> _loggedIn.value = Event(Unit)
                is Outcome.Error -> showMessage(result.message)
            }
        }
    }

    /** Called after the server settings dialog changes the data source. */
    fun onDataSourceChanged() {
        _serverMode.value = session.serverMode
    }

    companion object {
        const val FIELD_EMAIL = "email"
        const val FIELD_PASSWORD = "password"
    }
}

class SignupViewModel(
    private val repository: () -> AuthRepository = { ServiceLocator.authRepository() }
) : BaseViewModel() {

    private val _done = MutableLiveData<Event<String>>()
    val done: LiveData<Event<String>> = _done

    fun signup(
        username: String, fullName: String, email: String, phone: String,
        password: String, confirm: String, acceptedTerms: Boolean
    ) {
        val valid = validate(
            FIELD_USERNAME to Validators.username(username),
            FIELD_NAME to Validators.fullName(fullName),
            FIELD_EMAIL to Validators.email(email),
            FIELD_PHONE to Validators.phone(phone),
            FIELD_PASSWORD to Validators.password(password),
            FIELD_CONFIRM to when {
                confirm.isEmpty() -> com.vertexbank.app.R.string.error_required
                confirm != password -> com.vertexbank.app.R.string.error_password_match
                else -> null
            }
        )
        if (!valid) return
        if (!acceptedTerms) {
            showMessage("Please accept the terms to continue")
            return
        }
        if (loading.value == true) return

        launchWithLoading {
            when (val result = repository().signup(username, email, fullName, password, phone)) {
                is Outcome.Success -> _done.value = Event(result.data)
                is Outcome.Error -> showMessage(result.message)
            }
        }
    }

    companion object {
        const val FIELD_USERNAME = "username"
        const val FIELD_NAME = "name"
        const val FIELD_EMAIL = "email"
        const val FIELD_PHONE = "phone"
        const val FIELD_PASSWORD = "password"
        const val FIELD_CONFIRM = "confirm"
    }
}
