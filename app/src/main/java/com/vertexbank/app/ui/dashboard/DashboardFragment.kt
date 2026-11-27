package com.vertexbank.app.ui.dashboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.vertexbank.app.R
import com.vertexbank.app.databinding.FragmentDashboardBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.transactions.TransactionAdapter

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DashboardViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = TransactionAdapter()
        binding.rvRecent.adapter = adapter

        binding.tvGreeting.text = viewModel.greeting
        binding.tvMode.text = getString(
            if (viewModel.isServerMode) R.string.data_source_server_chip else R.string.data_source_offline_short
        )

        val nav = findNavController()
        binding.btnQuickTransfer.setOnClickListener { nav.navigate(R.id.action_dashboard_to_transfer) }
        binding.btnQuickDeposit.setOnClickListener { nav.navigate(R.id.action_dashboard_to_deposit) }
        binding.btnQuickBeneficiaries.setOnClickListener { nav.navigate(R.id.action_dashboard_to_beneficiaries) }
        binding.btnQuickOpen.setOnClickListener { nav.navigate(R.id.action_dashboard_to_open_account) }
        binding.btnOpenFirst.setOnClickListener { nav.navigate(R.id.action_dashboard_to_open_account) }
        binding.btnSeeAccounts.setOnClickListener {
            // Switch tab through the bottom navigation so each tab keeps its own back stack.
            requireActivity().findViewById<BottomNavigationView>(R.id.bottom_nav)?.selectedItemId = R.id.accountsFragment
        }

        viewModel.firstName.observe(viewLifecycleOwner) { binding.tvName.text = it }

        viewModel.summary.observe(viewLifecycleOwner) { s ->
            binding.tvTotal.text = s.total
            binding.tvOtherCurrencies.text = s.otherCurrencies
            binding.tvOtherCurrencies.isVisible = s.otherCurrencies.isNotEmpty()
            binding.tvAccountCount.text = resources.getQuantityString(R.plurals.active_accounts, s.accountCount, s.accountCount)
            binding.tvIncome.text = s.income
            binding.tvExpenses.text = s.expenses
            binding.cardNoAccount.isVisible = s.accountCount == 0
            binding.btnQuickTransfer.isEnabled = s.accountCount > 0
            binding.btnQuickDeposit.isEnabled = s.accountCount > 0
        }

        viewModel.recent.observe(viewLifecycleOwner) { items ->
            adapter.submitList(items)
            binding.tvRecentEmpty.isVisible = items.isEmpty()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
