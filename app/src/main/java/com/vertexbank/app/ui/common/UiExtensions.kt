package com.vertexbank.app.ui.common

import android.content.Context
import androidx.activity.enableEdgeToEdge
import android.view.View
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout

/** Text currently typed in a TextInputLayout. */
val TextInputLayout.value: String get() = editText?.text?.toString() ?: ""

/**
 * Shows [errorRes] under the field (or clears it). Returns true when the field is valid.
 * Used by every form for clear, per-field error states.
 */
fun TextInputLayout.check(@StringRes errorRes: Int?): Boolean {
    error = errorRes?.let { context.getString(it) }
    return errorRes == null
}

/** Removes the error as soon as the user edits the field again. */
fun TextInputLayout.clearErrorOnEdit() {
    editText?.doAfterTextChanged { if (error != null) error = null }
}

/** Implemented by activities that want snackbars shown above a view (e.g. the bottom navigation). */
interface SnackbarAnchorProvider {
    fun snackbarAnchor(): View?
}

/**
 * Shows a snackbar on the activity's content view, so the message is still visible when the
 * fragment navigates back right after a successful action.
 */
fun Fragment.snack(message: String, long: Boolean = false) {
    val act = activity ?: return
    val root = act.findViewById<View>(android.R.id.content) ?: return
    val bar = Snackbar.make(root, message, if (long) Snackbar.LENGTH_LONG else Snackbar.LENGTH_SHORT)
    (act as? SnackbarAnchorProvider)?.snackbarAnchor()?.let { bar.anchorView = it }
    bar.show()
}

/**
 * Edge-to-edge (required on Android 15+): pads the view so content is not drawn under the
 * status bar / navigation bar / keyboard.
 */
fun View.applySystemBarInsets(top: Boolean = true, bottom: Boolean = true) {
    val initialTop = paddingTop
    val initialBottom = paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        v.updatePadding(
            top = initialTop + if (top) bars.top else 0,
            bottom = initialBottom + if (bottom) maxOf(bars.bottom, ime.bottom) else 0
        )
        insets
    }
}

/** Combines two LiveData sources into one (used by ViewModels to build UI state). */
fun <A, B, R> combine(a: LiveData<A>, b: LiveData<B>, block: (A?, B?) -> R): LiveData<R> =
    MediatorLiveData<R>().apply {
        addSource(a) { value = block(it, b.value) }
        addSource(b) { value = block(a.value, it) }
    }


/** Fills an exposed dropdown menu and reports the chosen index. */
fun MaterialAutoCompleteTextView.bindItems(items: List<String>, onSelected: (Int) -> Unit) {
    // Material's simple-items adapter never filters, so all items stay visible after rotation.
    setSimpleItems(items.toTypedArray())
    setOnItemClickListener { _, _, position, _ -> onSelected(position) }
}

/** Navigation argument bundle holding one Long value (e.g. an account id). */
fun longArg(key: String, value: Long): android.os.Bundle = android.os.Bundle().apply { putLong(key, value) }

/**
 * Edge-to-edge with light status-bar icons: every screen starts with the navy brand bar,
 * so white icons are readable in both light and dark mode.
 */
fun androidx.activity.ComponentActivity.enableVertexEdgeToEdge() {
    enableEdgeToEdge(
        statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    )
}
