package com.vertexbank.app.ui.transfer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vertexbank.app.R
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.repository.TransferType
import com.vertexbank.app.databinding.FragmentTransferBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindFieldErrors
import com.vertexbank.app.ui.common.bindItems
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.value
import com.vertexbank.app.util.Format

class TransferFragment : Fragment() {

    private var _binding: FragmentTransferBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TransferViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTransferBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindMessages(viewModel)
        bindFieldErrors(
            viewModel, mapOf(
                TransferViewModel.F_FROM to binding.tilFrom,
                TransferViewModel.F_TO_OWN to binding.tilToOwn,
                TransferViewModel.F_BEN to binding.tilBeneficiary,
                TransferViewModel.F_ACCOUNT to binding.tilAccountNumber,
                TransferViewModel.F_NAME to binding.tilRecipientName,
                TransferViewModel.F_AMOUNT to binding.tilAmount,
                TransferViewModel.F_DESC to binding.tilDescription
            )
        )

        binding.toggleType.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.setType(
                when (checkedId) {
                    R.id.btn_type_beneficiary -> TransferType.BENEFICIARY
                    R.id.btn_type_other -> TransferType.OTHER_BANK
                    else -> TransferType.OWN_ACCOUNT
                }
            )
        }
        binding.btnManageBeneficiaries.setOnClickListener {
            findNavController().navigate(R.id.action_transfer_to_beneficiaries)
        }
        binding.btnReview.setOnClickListener {
            viewModel.review(
                accountNumber = binding.tilAccountNumber.value,
                recipientName = binding.tilRecipientName.value,
                amountText = binding.tilAmount.value,
                description = binding.tilDescription.value
            )
        }

        viewModel.type.observe(viewLifecycleOwner) { type ->
            val buttonId = when (type) {
                TransferType.BENEFICIARY -> R.id.btn_type_beneficiary
                TransferType.OTHER_BANK -> R.id.btn_type_other
                else -> R.id.btn_type_own
            }
            if (binding.toggleType.checkedButtonId != buttonId) binding.toggleType.check(buttonId)
            binding.tilToOwn.isVisible = type == TransferType.OWN_ACCOUNT
            binding.groupBeneficiary.isVisible = type == TransferType.BENEFICIARY
            binding.groupOther.isVisible = type == TransferType.OTHER_BANK
        }

        viewModel.accounts.observe(viewLifecycleOwner) { accounts ->
            val labels = accounts.map { label(it) }
            binding.ddFrom.bindItems(labels) { viewModel.setFrom(accounts[it].accountId) }
            binding.ddToOwn.bindItems(labels) {
                viewModel.toOwnId = accounts[it].accountId
                viewModel.clearError(TransferViewModel.F_TO_OWN)
            }
            // Default source = first account
            if (viewModel.fromIdValue() == -1L && accounts.isNotEmpty()) {
                viewModel.setFrom(accounts.first().accountId)
            }
            accounts.firstOrNull { it.accountId == viewModel.fromIdValue() }
                ?.let { binding.ddFrom.setText(label(it), false) }
            accounts.firstOrNull { it.accountId == viewModel.toOwnId }
                ?.let { binding.ddToOwn.setText(label(it), false) }
            binding.btnReview.isEnabled = accounts.isNotEmpty()
        }

        viewModel.beneficiaries.observe(viewLifecycleOwner) { list ->
            binding.ddBeneficiary.bindItems(list.map { "${it.beneficiaryName} · ${Format.maskedAccount(it.accountNumber)}" }) {
                viewModel.beneficiaryId = list[it].beneficiaryId
                viewModel.clearError(TransferViewModel.F_BEN)
            }
            list.firstOrNull { it.beneficiaryId == viewModel.beneficiaryId }?.let {
                binding.ddBeneficiary.setText("${it.beneficiaryName} · ${Format.maskedAccount(it.accountNumber)}", false)
            }
            binding.tilBeneficiary.helperText = if (list.isEmpty()) getString(R.string.no_beneficiaries_hint) else null
        }

        viewModel.fromAccount.observe(viewLifecycleOwner) { acc ->
            binding.tilFrom.helperText = acc?.let { getString(R.string.available_balance, Format.money(it.balance, it.currency)) }
            binding.tilAmount.prefixText = acc?.currency?.let { "$it " }
        }

        viewModel.confirm.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let { pending ->
                MaterialAlertDialogBuilder(requireContext())
                    .setIcon(R.drawable.ic_send)
                    .setTitle(R.string.confirm_transfer_title)
                    .setMessage(pending.summary)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.action_confirm) { _, _ -> viewModel.execute(pending.request) }
                    .show()
            }
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.visibility = if (loading) View.VISIBLE else View.INVISIBLE
            binding.btnReview.isEnabled = !loading
        }

        viewModel.done.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let {
                binding.etAmount.text = null
                binding.etDescription.text = null
                binding.etAccountNumber.text = null
                binding.etRecipientName.text = null
            }
        }
    }

    private fun label(a: AccountEntity) =
        "${Format.accountType(a.accountType)} ${Format.maskedAccount(a.accountNumber)} · ${Format.money(a.balance, a.currency)}"

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
