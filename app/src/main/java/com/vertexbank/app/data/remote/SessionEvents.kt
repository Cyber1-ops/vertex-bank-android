package com.vertexbank.app.data.remote

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.vertexbank.app.util.Event

/**
 * Raised when the server answers 401 (e.g. the server was restarted, so the HTTP session is gone).
 * MainActivity observes it and sends the user back to the login screen.
 */
object SessionEvents {
    private val _expired = MutableLiveData<Event<Unit>>()
    val expired: LiveData<Event<Unit>> = _expired

    fun notifyExpired() {
        _expired.postValue(Event(Unit)) // called from OkHttp's background thread
    }
}
