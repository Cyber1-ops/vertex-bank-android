package com.vertexbank.app.ui.auth

import android.app.Dialog
import android.os.Bundle
import android.util.Patterns
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vertexbank.app.R
import com.vertexbank.app.databinding.DialogServerSettingsBinding
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.ui.common.value

/**
 * Lets the user choose the data source before logging in:
 *  - Offline demo (Room only), or
 *  - Vertex Bank web backend (Retrofit) with Room as a local cache.
 * A DialogFragment is used so the dialog survives screen rotation.
 */
class ServerSettingsDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogServerSettingsBinding.inflate(layoutInflater)
        val session = ServiceLocator.session

        if (savedInstanceState == null) {
            binding.switchServer.isChecked = session.serverMode
            binding.etUrl.setText(session.serverUrl)
        }
        binding.tilUrl.isVisible = binding.switchServer.isChecked
        binding.switchServer.setOnCheckedChangeListener { _, checked -> binding.tilUrl.isVisible = checked }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.server_settings_title)
            .setView(binding.root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_save, null) // overridden below to validate first
            .create()

        dialog.setOnShowListener {
            dialog.getButton(Dialog.BUTTON_POSITIVE).setOnClickListener {
                val server = binding.switchServer.isChecked
                var url = binding.tilUrl.value.trim()
                if (server) {
                    if (!url.endsWith("/")) url += "/"
                    if (!Patterns.WEB_URL.matcher(url).matches() || !url.startsWith("http")) {
                        binding.tilUrl.error = getString(R.string.error_url)
                        return@setOnClickListener
                    }
                }
                val changed = server != session.serverMode || (server && url != session.serverUrl)
                if (changed) {
                    session.serverMode = server
                    if (server) session.serverUrl = url
                    session.cookies = emptySet()
                    ServiceLocator.onDataSourceChanged()
                }
                parentFragmentManager.setFragmentResult(RESULT_KEY, Bundle().apply { putBoolean("changed", changed) })
                dismiss()
            }
        }
        return dialog
    }

    companion object {
        const val TAG = "server_settings"
        const val RESULT_KEY = "server_settings_result"
    }
}
