package com.vertexbank.app.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.vertexbank.app.BuildConfig
import com.vertexbank.app.R
import com.vertexbank.app.databinding.FragmentSettingsBinding
import com.vertexbank.app.ui.common.AppViewModelFactory

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SettingsViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.rgTheme.check(
            when (viewModel.themeMode) {
                AppCompatDelegate.MODE_NIGHT_NO -> R.id.rb_light
                AppCompatDelegate.MODE_NIGHT_YES -> R.id.rb_dark
                else -> R.id.rb_system
            }
        )
        binding.rgTheme.setOnCheckedChangeListener { _, id ->
            viewModel.setTheme(
                when (id) {
                    R.id.rb_light -> AppCompatDelegate.MODE_NIGHT_NO
                    R.id.rb_dark -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
            )
        }

        if (viewModel.isServerMode) {
            binding.tvMode.setText(R.string.settings_server_mode)
            binding.tvModeDetails.text = getString(R.string.settings_server_details, viewModel.serverUrl)
        } else {
            binding.tvMode.setText(R.string.settings_offline_mode)
            binding.tvModeDetails.setText(R.string.settings_offline_details)
        }
        binding.tvVersion.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
