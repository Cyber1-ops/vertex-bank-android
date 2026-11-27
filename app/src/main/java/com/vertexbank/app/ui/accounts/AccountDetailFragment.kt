package com.vertexbank.app.ui.accounts

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.getSystemService
import com.vertexbank.app.ui.common.longArg
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vertexbank.app.R
import com.vertexbank.app.databinding.FragmentAccountDetailBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindItems
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.snack
import com.vertexbank.app.ui.transactions.TransactionAdapter
import com.vertexbank.app.util.BankOptions
import com.vertexbank.app.util.Format

class AccountDetailFragment : Fragment() {

    private var _binding: FragmentAccountDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AccountDetailViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAccountDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = TransactionAdapter()
        binding.rvTransactions.adapter = adapter
        bindMessages(viewModel)

        binding.ddType.bindItems(BankOptions.accountTypeLabels()) { viewModel.typeIndex = it }
        binding.ddCurrency.bindItems(BankOptions.CURRENCIES) { viewModel.currencyIndex = it }

        binding.chipsFilter.setOnCheckedStateChangeListener { _, ids ->
            viewModel.setFilter(
                when (ids.firstOrNull()) {
                    R.id.chip_in -> TxFilter.IN
                    R.id.chip_out -> TxFilter.OUT
                    else -> TxFilter.ALL
                }
            )
        }

        binding.btnDeposit.setOnClickListener {
            findNavController().navigate(R.id.action_account_detail_to_deposit, longArg("accountId", viewModel.accountId))
        }
        binding.btnTransfer.setOnClickListener {
            findNavController().navigate(R.id.action_account_detail_to_transfer)
        }
        binding.btnSave.setOnClickListener { viewModel.save() }
        binding.btnClose.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setIcon(R.drawable.ic_delete)
                .setTitle(R.string.close_account_title)
                .setMessage(R.string.close_account_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_close_account) { _, _ -> viewModel.close() }
                .show()
        }

        viewModel.account.observe(viewLifecycleOwner) { account ->
            if (account == null) return@observe
            binding.tvType.text = "${Format.accountType(account.accountType)} account"
            binding.tvBalance.text = Format.money(account.balance, account.currency)
            binding.tvNumber.text = account.accountNumber.chunked(4).joinToString(" ")
            binding.tvMeta.text = getString(
                R.string.account_meta, account.currency,
                account.status.lowercase().replaceFirstChar(Char::uppercase), Format.date(account.createdAt)
            )
            // Pre-select the account's current values unless the user already picked something.
            if (viewModel.typeIndex == -1) {
                binding.ddType.setText(Format.accountType(account.accountType), false)
            }
            if (viewModel.currencyIndex == -1) {
                binding.ddCurrency.setText(account.currency, false)
            }
            binding.btnCopy.setOnClickListener {
                requireContext().getSystemService<ClipboardManager>()
                    ?.setPrimaryClip(ClipData.newPlainText("Account number", account.accountNumber))
                snack(getString(R.string.copied))
            }
        }

        viewModel.transactions.observe(viewLifecycleOwner) { items ->
            adapter.submitList(items)
            binding.tvEmpty.isVisible = items.isEmpty()
        }
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.btnSave.isEnabled = !loading
            binding.btnClose.isEnabled = !loading
        }
        viewModel.closed.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let { findNavController().navigateUp() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
