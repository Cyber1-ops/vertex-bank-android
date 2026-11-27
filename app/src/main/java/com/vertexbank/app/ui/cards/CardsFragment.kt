package com.vertexbank.app.ui.cards

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vertexbank.app.R
import com.vertexbank.app.databinding.DialogApplyCardBinding
import com.vertexbank.app.databinding.FragmentCardsBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindItems
import com.vertexbank.app.ui.common.bindMessages
import com.vertexbank.app.ui.common.snack
import com.vertexbank.app.util.Format

class CardsFragment : Fragment() {

    private var _binding: FragmentCardsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CardsViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCardsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindMessages(viewModel)

        val cardAdapter = CardAdapter { card, frozen -> viewModel.setFrozen(card, frozen) }
        binding.rvCards.adapter = cardAdapter

        val appAdapter = ApplicationAdapter(
            showApprove = !viewModel.isServerMode,
            onCancel = { viewModel.cancel(it) },
            onApprove = { viewModel.approveOffline(it) }
        )
        binding.rvApplications.adapter = appAdapter
        binding.tvPendingHint.setText(
            if (viewModel.isServerMode) R.string.cards_pending_hint_server else R.string.cards_pending_hint_offline
        )

        binding.fabApply.setOnClickListener {
            if (viewModel.accounts.value.isNullOrEmpty()) {
                snack(getString(R.string.need_account_first))
            } else if (childFragmentManager.findFragmentByTag(ApplyCardDialog.TAG) == null) {
                ApplyCardDialog().show(childFragmentManager, ApplyCardDialog.TAG)
            }
        }

        viewModel.holderName.observe(viewLifecycleOwner) { cardAdapter.holderName = it }
        viewModel.cards.observe(viewLifecycleOwner) { cards ->
            cardAdapter.submitList(cards)
            binding.tvNoCards.isVisible = cards.isEmpty()
        }
        viewModel.pending.observe(viewLifecycleOwner) { items ->
            appAdapter.submitList(items)
            binding.tvPendingTitle.isVisible = items.isNotEmpty()
            binding.tvPendingHint.isVisible = items.isNotEmpty()
        }
        viewModel.loading.observe(viewLifecycleOwner) { binding.fabApply.isEnabled = !it }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

/**
 * "Apply for a card" dialog. It shares CardsViewModel with its parent fragment, so the
 * chosen account / card type survive rotation.
 */
class ApplyCardDialog : DialogFragment() {

    private val viewModel: CardsViewModel by viewModels(
        ownerProducer = { requireParentFragment() },
        factoryProducer = { AppViewModelFactory }
    )

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogApplyCardBinding.inflate(layoutInflater)
        val accounts = viewModel.accounts.value.orEmpty()
        val labels = accounts.map {
            "${Format.accountType(it.accountType)} ${Format.maskedAccount(it.accountNumber)} · ${it.currency}"
        }
        binding.ddAccount.bindItems(labels) { viewModel.applyAccountIndex = it }
        labels.getOrNull(viewModel.applyAccountIndex)?.let { binding.ddAccount.setText(it, false) }

        binding.toggleType.check(if (viewModel.applyTypeIndex == 1) R.id.btn_credit else R.id.btn_debit)
        binding.toggleType.addOnButtonCheckedListener { _, id, checked ->
            if (checked) viewModel.applyTypeIndex = if (id == R.id.btn_credit) 1 else 0
        }

        return MaterialAlertDialogBuilder(requireContext())
            .setIcon(R.drawable.ic_card)
            .setTitle(R.string.action_apply_card)
            .setView(binding.root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_submit) { _, _ -> viewModel.apply() }
            .create()
    }

    companion object {
        const val TAG = "apply_card"
    }
}
