package com.vertexbank.app.ui.beneficiaries

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.vertexbank.app.ui.common.longArg
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.vertexbank.app.R
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.databinding.FragmentBeneficiariesBinding
import com.vertexbank.app.ui.common.AppViewModelFactory
import com.vertexbank.app.ui.common.bindMessages

class BeneficiariesFragment : Fragment() {

    private var _binding: FragmentBeneficiariesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BeneficiariesViewModel by viewModels { AppViewModelFactory }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBeneficiariesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bindMessages(viewModel)
        val nav = findNavController()

        val adapter = BeneficiaryAdapter(
            onEdit = { nav.navigate(R.id.action_beneficiaries_to_edit, longArg("beneficiaryId", it.beneficiaryId)) },
            onSend = { nav.navigate(R.id.action_beneficiaries_to_transfer, longArg("beneficiaryId", it.beneficiaryId)) },
            onDelete = { confirmDelete(it) }
        )
        binding.rvBeneficiaries.adapter = adapter

        // Swipe left/right to delete (with Undo).
        ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false
            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
                val position = vh.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val item = adapter.getItem(position)
                // Redraw the row; it disappears for real when Room emits the updated list.
                adapter.notifyItemChanged(position)
                viewModel.delete(item)
            }
        }).attachToRecyclerView(binding.rvBeneficiaries)

        binding.fabAdd.setOnClickListener { nav.navigate(R.id.action_beneficiaries_to_edit) }

        viewModel.beneficiaries.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
            binding.empty.isVisible = list.isEmpty()
        }
        viewModel.deleted.observe(viewLifecycleOwner) { event ->
            event.getIfNotHandled()?.let { deleted ->
                Snackbar.make(binding.root, getString(R.string.beneficiary_deleted, deleted.beneficiaryName), Snackbar.LENGTH_LONG)
                    .setAction(R.string.action_undo) { viewModel.undoDelete(deleted) }
                    .show()
            }
        }
    }

    private fun confirmDelete(b: BeneficiaryEntity) {
        MaterialAlertDialogBuilder(requireContext())
            .setIcon(R.drawable.ic_delete)
            .setTitle(R.string.delete_beneficiary_title)
            .setMessage(getString(R.string.delete_beneficiary_message, b.beneficiaryName))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.action_delete) { _, _ -> viewModel.delete(b) }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
