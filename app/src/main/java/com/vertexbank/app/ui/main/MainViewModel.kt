package com.vertexbank.app.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.repository.AccountRepository
import com.vertexbank.app.data.repository.AuthRepository
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Outcome
import kotlinx.coroutines.launch

/** Activity-level state: logout and manual "sync with server". */
class MainViewModel(
    private val session: SessionManager,
    private val authRepository: AuthRepository,
    private val accountRepository: AccountRepository
) : ViewModel() {

    val isLoggedIn: Boolean get() = session.isLoggedIn
    val isServerMode: Boolean get() = session.serverMode

    private val _loggedOut = MutableLiveData<Event<Unit>>()
    val loggedOut: LiveData<Event<Unit>> = _loggedOut

    private val _syncMessage = MutableLiveData<Event<String>>()
    val syncMessage: LiveData<Event<String>> = _syncMessage

    init {
        // Server mode: refresh the Room cache once now. After that TransferWatchService keeps it
        // in sync every few seconds (also in the background) and posts "money received" alerts.
        if (session.serverMode && session.isLoggedIn) sync(silent = true)
    }

    fun sync(silent: Boolean = false) {
        viewModelScope.launch {
            when (val r = accountRepository.refresh(session.userId)) {
                is Outcome.Success -> if (!silent) _syncMessage.value = Event("Synced with Vertex Bank server")
                is Outcome.Error -> _syncMessage.value = Event(r.message)
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _loggedOut.value = Event(Unit)
        }
    }
}
