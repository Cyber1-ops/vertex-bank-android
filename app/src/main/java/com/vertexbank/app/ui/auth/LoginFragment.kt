package com.vertexbank.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.vertexbank.app.R
import com.vertexbank.app.data.local.DemoSeeder
import com.vertexbank.app.databinding.FragmentLoginBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.applySystemBarInsets
import com.vertexbank.app.ui.common.bindFieldErrors
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.value
import com.vertexbank.app.ui.main.MainActivity

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LoginViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.header.applySystemBarInsets(top = true, bottom = false)
        binding.scroll.applySystemBarInsets(top = false, bottom = true)

        bindFieldErrors(
            viewModel, mapOf(
                LoginViewModel.FIELD_EMAIL to binding.tilEmail,
                LoginViewModel.FIELD_PASSWORD to binding.tilPassword
            )
        )
        bindMessages(viewModel)

        binding.btnLogin.setOnClickListener { submit() }
        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) { submit(); true } else false
        }
        binding.btnFillDemo.setOnClickListener {
            binding.etEmail.setText(DemoSeeder.DEMO_EMAIL)
            binding.etPassword.setText(DemoSeeder.DEMO_PASSWORD)
        }
        binding.btnGoSignup.setOnClickListener {
            findNavController().navigate(R.id.action_login_to_signup)
        }
        binding.btnAbout.setOnClickListener {
            findNavController().navigate(R.id.action_login_to_about)
        }
        binding.chipDataSource.setOnClickListener {
            ServerSettingsDialog().show(childFragmentManager, ServerSettingsDialog.TAG)
        }
        // The dialog tells us when the data source changed.
        childFragmentManager.setFragmentResultListener(ServerSettingsDialog.RESULT_KEY, viewLifecycleOwner) { _, _ ->
            viewModel.onDataSourceChanged()
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.visibility = if (loading) View.VISIBLE else View.INVISIBLE
            binding.btnLogin.isEnabled = !loading
        }
        viewModel.serverMode.observe(viewLifecycleOwner) { server ->
            binding.chipDataSource.text =
                if (server) getString(R.string.data_source_server_short, viewModel.serverUrl)
                else getString(R.string.data_source_offline_short)
            binding.chipDataSource.setIconResource(if (server) R.drawable.ic_cloud else R.drawable.ic_offline)
            binding.cardDemo.isVisible = !server
        }
        viewModel.loggedIn.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let {
                startActivity(Intent(requireContext(), MainActivity::class.java))
                requireActivity().finish()
            }
        }
    }

    private fun submit() {
        viewModel.login(binding.tilEmail.value, binding.tilPassword.value)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
