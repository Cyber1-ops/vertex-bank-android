package com.vertexbank.app.ui.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.vertexbank.app.R
import com.vertexbank.app.databinding.FragmentMoreBinding
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.main.MainViewModel

class MoreFragment : Fragment() {

    private var _binding: FragmentMoreBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MoreViewModel by viewModels { AppViewModelFactory }
    /** Shared with MainActivity, which handles the logout navigation. */
    private val mainViewModel: MainViewModel by activityViewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMoreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val nav = findNavController()
        binding.rowProfile.setOnClickListener { nav.navigate(R.id.action_more_to_profile) }
        binding.rowBeneficiaries.setOnClickListener { nav.navigate(R.id.action_more_to_beneficiaries) }
        binding.rowSettings.setOnClickListener { nav.navigate(R.id.action_more_to_settings) }
        binding.rowAbout.setOnClickListener { nav.navigate(R.id.action_more_to_about) }
        binding.btnLogout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setIcon(R.drawable.ic_logout)
                .setTitle(R.string.action_logout)
                .setMessage(R.string.logout_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_logout) { _, _ -> mainViewModel.logout() }
                .show()
        }

        val session = ServiceLocator.session
        binding.tvMode.text = if (session.serverMode) getString(R.string.data_source_server_short, session.serverUrl)
        else getString(R.string.data_source_offline_short)

        viewModel.user.observe(viewLifecycleOwner) { user ->
            if (user == null) return@observe
            binding.tvName.text = user.fullName.ifBlank { user.username }
            binding.tvEmail.text = user.email
            binding.tvInitials.text = user.fullName.ifBlank { user.username }
                .split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
