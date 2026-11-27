package com.vertexbank.app.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.vertexbank.app.databinding.FragmentProfileBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindFieldErrors
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.value

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindMessages(viewModel)
        bindFieldErrors(
            viewModel, mapOf(
                ProfileViewModel.F_NAME to binding.tilName,
                ProfileViewModel.F_EMAIL to binding.tilEmail,
                ProfileViewModel.F_PHONE to binding.tilPhone,
                ProfileViewModel.F_ADDRESS to binding.tilAddress,
                ProfileViewModel.F_CURRENT to binding.tilCurrent,
                ProfileViewModel.F_NEW to binding.tilNew,
                ProfileViewModel.F_CONFIRM to binding.tilConfirm
            )
        )

        // Fill the form from Room once; after rotation the EditTexts restore what the user typed.
        var filled = savedInstanceState != null
        viewModel.user.observe(viewLifecycleOwner) { user ->
            if (user == null) return@observe
            binding.etUsername.setText(user.username)
            if (!filled) {
                binding.etName.setText(user.fullName)
                binding.etEmail.setText(user.email)
                binding.etPhone.setText(user.phone.orEmpty())
                binding.etAddress.setText(user.address.orEmpty())
                filled = true
            }
        }

        binding.btnSaveContact.setOnClickListener {
            viewModel.saveContact(binding.tilName.value, binding.tilEmail.value, binding.tilPhone.value, binding.tilAddress.value)
        }
        binding.btnChangePassword.setOnClickListener {
            viewModel.changePassword(binding.tilCurrent.value, binding.tilNew.value, binding.tilConfirm.value)
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.visibility = if (loading) View.VISIBLE else View.INVISIBLE
            binding.btnSaveContact.isEnabled = !loading
            binding.btnChangePassword.isEnabled = !loading
        }
        viewModel.passwordChanged.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let {
                binding.etCurrent.text = null
                binding.etNew.text = null
                binding.etConfirm.text = null
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
