package com.vertexbank.app.ui.deposit

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.vertexbank.app.R
import com.vertexbank.app.data.repository.DepositMethod
import com.vertexbank.app.databinding.FragmentDepositBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindFieldErrors
import com.vertexbank.app.ui.common.bindItems
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.value
import com.vertexbank.app.util.Format

class DepositFragment : Fragment() {

    private var _binding: FragmentDepositBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DepositViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDepositBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindMessages(viewModel)
        bindFieldErrors(
            viewModel, mapOf(
                DepositViewModel.F_ACCOUNT to binding.tilAccount,
                DepositViewModel.F_AMOUNT to binding.tilAmount,
                DepositViewModel.F_EXTRA to binding.tilExtra
            )
        )

        binding.toggleMethod.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val method = when (checkedId) {
                R.id.btn_atm -> DepositMethod.ATM
                R.id.btn_paypal -> DepositMethod.PAYPAL
                else -> DepositMethod.CARD
            }
            if (viewModel.method.value != method) {
                binding.etExtra.text = null
                viewModel.setMethod(method)
            }
        }

        viewModel.method.observe(viewLifecycleOwner) { method ->
            val (buttonId, hint, inputType) = when (method) {
                DepositMethod.ATM -> Triple(R.id.btn_atm, R.string.hint_atm_location, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
                DepositMethod.PAYPAL -> Triple(R.id.btn_paypal, R.string.hint_paypal_email, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
                else -> Triple(R.id.btn_card, R.string.hint_card_number, InputType.TYPE_CLASS_NUMBER)
            }
            if (binding.toggleMethod.checkedButtonId != buttonId) binding.toggleMethod.check(buttonId)
            binding.tilExtra.hint = getString(hint)
            binding.etExtra.inputType = inputType
        }

        viewModel.accounts.observe(viewLifecycleOwner) { accounts ->
            val labels = accounts.map {
                "${Format.accountType(it.accountType)} ${Format.maskedAccount(it.accountNumber)} · ${it.currency}"
            }
            binding.ddAccount.bindItems(labels) {
                viewModel.accountId = accounts[it].accountId
                viewModel.clearError(DepositViewModel.F_ACCOUNT)
            }
            if (accounts.none { it.accountId == viewModel.accountId } && accounts.isNotEmpty()) {
                viewModel.accountId = accounts.first().accountId
            }
            val index = accounts.indexOfFirst { it.accountId == viewModel.accountId }
            if (index >= 0) binding.ddAccount.setText(labels[index], false)
        }

        binding.btnDeposit.setOnClickListener {
            viewModel.deposit(binding.tilAmount.value, binding.tilExtra.value)
        }
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.visibility = if (loading) View.VISIBLE else View.INVISIBLE
            binding.btnDeposit.isEnabled = !loading
        }
        viewModel.done.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let { findNavController().navigateUp() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
