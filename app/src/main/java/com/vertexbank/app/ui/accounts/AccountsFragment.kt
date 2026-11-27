package com.vertexbank.app.ui.accounts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.vertexbank.app.ui.common.longArg
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.vertexbank.app.R
import com.vertexbank.app.databinding.FragmentAccountsBinding
import com.vertexbank.app.ui.common.AppViewModelFactory

class AccountsFragment : Fragment() {

    private var _binding: FragmentAccountsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AccountsViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAccountsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = AccountAdapter { account ->
            findNavController().navigate(
                R.id.action_accounts_to_account_detail,
                longArg("accountId", account.accountId)
            )
        }
        binding.rvAccounts.adapter = adapter
        binding.fabOpen.setOnClickListener {
            findNavController().navigate(R.id.action_accounts_to_open_account)
        }
        viewModel.accounts.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.empty.isVisible = list.isEmpty()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
