package com.vertexbank.app.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.vertexbank.app.databinding.FragmentSignupBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.applySystemBarInsets
import com.vertexbank.app.ui.common.bindFieldErrors
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.snack
import com.vertexbank.app.ui.common.value

class SignupFragment : Fragment() {

    private var _binding: FragmentSignupBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SignupViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSignupBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.toolbar.applySystemBarInsets(top = true, bottom = false)
        binding.scroll.applySystemBarInsets(top = false, bottom = true)
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        bindFieldErrors(
            viewModel, mapOf(
                SignupViewModel.FIELD_USERNAME to binding.tilUsername,
                SignupViewModel.FIELD_NAME to binding.tilName,
                SignupViewModel.FIELD_EMAIL to binding.tilEmail,
                SignupViewModel.FIELD_PHONE to binding.tilPhone,
                SignupViewModel.FIELD_PASSWORD to binding.tilPassword,
                SignupViewModel.FIELD_CONFIRM to binding.tilConfirm
            )
        )
        bindMessages(viewModel)

        binding.btnSignup.setOnClickListener {
            viewModel.signup(
                username = binding.tilUsername.value,
                fullName = binding.tilName.value,
                email = binding.tilEmail.value,
                phone = binding.tilPhone.value,
                password = binding.tilPassword.value,
                confirm = binding.tilConfirm.value,
                acceptedTerms = binding.cbTerms.isChecked
            )
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.visibility = if (loading) View.VISIBLE else View.INVISIBLE
            binding.btnSignup.isEnabled = !loading
        }
        viewModel.done.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let { message ->
                snack(message, long = true)
                findNavController().navigateUp()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
