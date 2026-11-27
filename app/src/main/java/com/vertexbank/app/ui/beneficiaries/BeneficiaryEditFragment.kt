package com.vertexbank.app.ui.beneficiaries

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vertexbank.app.R
import com.vertexbank.app.databinding.FragmentBeneficiaryEditBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindFieldErrors
import com.vertexbank.app.ui.common.bindItems
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.value
import com.vertexbank.app.util.BankOptions

class BeneficiaryEditFragment : Fragment() {

    private var _binding: FragmentBeneficiaryEditBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BeneficiaryEditViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBeneficiaryEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindMessages(viewModel)
        bindFieldErrors(
            viewModel, mapOf(
                BeneficiaryEditViewModel.F_NAME to binding.tilName,
                BeneficiaryEditViewModel.F_ACCOUNT to binding.tilAccount,
                BeneficiaryEditViewModel.F_BANK to binding.tilBank
            )
        )
        binding.ddBank.bindItems(BankOptions.BANKS) { viewModel.clearError(BeneficiaryEditViewModel.F_BANK) }

        if (viewModel.isEdit) {
            binding.tvHeading.setText(R.string.beneficiary_edit_heading)
            (activity as? AppCompatActivity)?.supportActionBar?.setTitle(R.string.title_beneficiary_edit_existing)
            binding.btnDelete.isVisible = true
        } else if (savedInstanceState == null) {
            binding.ddBank.setText(BankOptions.BANKS.first(), false)
        }

        // Fill the form once with the stored values (not again after rotation).
        viewModel.existing.observe(viewLifecycleOwner) { b ->
            if (b != null && savedInstanceState == null && binding.etName.text.isNullOrEmpty()) {
                binding.etName.setText(b.beneficiaryName)
                binding.etAccount.setText(b.accountNumber)
                binding.ddBank.setText(b.bankName, false)
            }
        }

        binding.btnSave.setOnClickListener {
            viewModel.save(binding.tilName.value, binding.tilAccount.value, binding.tilBank.value)
        }
        binding.btnDelete.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setIcon(R.drawable.ic_delete)
                .setTitle(R.string.delete_beneficiary_title)
                .setMessage(getString(R.string.delete_beneficiary_message, binding.tilName.value))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_delete) { _, _ -> viewModel.delete() }
                .show()
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.visibility = if (loading) View.VISIBLE else View.INVISIBLE
            binding.btnSave.isEnabled = !loading
            binding.btnDelete.isEnabled = !loading
        }
        viewModel.saved.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let { findNavController().navigateUp() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
