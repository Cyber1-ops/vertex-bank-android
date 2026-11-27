package com.vertexbank.app.ui.common

import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.material.textfield.TextInputLayout
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Outcome
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Common state for screens that run background work:
 *  - loading:  shows a progress indicator / disables buttons
 *  - message:  one-shot snackbar text
 *  - errors:   per-field validation errors (field key -> string resource). Kept in the
 *              ViewModel so they survive screen rotation.
 */
abstract class BaseViewModel : ViewModel() {

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _message = MutableLiveData<Event<String>>()
    val message: LiveData<Event<String>> = _message

    private val _errors = MutableLiveData<Map<String, Int>>(emptyMap())
    val errors: LiveData<Map<String, Int>> = _errors

    protected fun showMessage(text: String) {
        _message.value = Event(text)
    }

    /** Stores the non-null errors; returns true when the form is valid. */
    protected fun validate(vararg checks: Pair<String, Int?>): Boolean {
        val found = checks.mapNotNull { (key, err) -> err?.let { key to it } }.toMap()
        _errors.value = found
        return found.isEmpty()
    }

    fun clearError(field: String) {
        val current = _errors.value ?: return
        if (field in current) _errors.value = current - field
    }

    /** Runs [block] in viewModelScope (cancelled automatically when the ViewModel is cleared). */
    protected fun launchWithLoading(block: suspend () -> Unit): Job = viewModelScope.launch {
        _loading.value = true
        try {
            block()
        } finally {
            _loading.value = false
        }
    }

    /** Shows the outcome's message and returns true on success. */
    protected fun handle(outcome: Outcome<String>): Boolean = when (outcome) {
        is Outcome.Success -> { showMessage(outcome.data); true }
        is Outcome.Error -> { showMessage(outcome.message); false }
    }
}

/**
 * Connects the ViewModel's field errors to TextInputLayouts:
 * shows/clears errors and removes an error when the user edits that field.
 */
fun Fragment.bindFieldErrors(vm: BaseViewModel, fields: Map<String, TextInputLayout>) {
    fields.forEach { (key, til) ->
        til.editText?.doAfterTextChanged { if (til.error != null) vm.clearError(key) }
    }
    vm.errors.observe(viewLifecycleOwner) { errors ->
        fields.forEach { (key, til) ->
            til.error = errors[key]?.let { getString(it) }
        }
    }
}

/** Observes one-shot messages and shows them in a Snackbar. */
fun Fragment.bindMessages(vm: BaseViewModel) {
    vm.message.observe(viewLifecycleOwner) { event ->
        event.getIfNotHandled()?.let { snack(it, long = true) }
    }
}
