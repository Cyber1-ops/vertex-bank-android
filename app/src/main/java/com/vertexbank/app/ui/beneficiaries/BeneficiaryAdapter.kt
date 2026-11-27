package com.vertexbank.app.ui.beneficiaries

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.databinding.ItemBeneficiaryBinding
import com.vertexbank.app.util.Format

class BeneficiaryAdapter(
    private val onEdit: (BeneficiaryEntity) -> Unit,
    private val onSend: (BeneficiaryEntity) -> Unit,
    private val onDelete: (BeneficiaryEntity) -> Unit
) : ListAdapter<BeneficiaryEntity, BeneficiaryAdapter.Holder>(Diff) {

    class Holder(val binding: ItemBeneficiaryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemBeneficiaryBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val b = getItem(position)
        with(holder.binding) {
            tvInitials.text = b.beneficiaryName.split(" ").filter { it.isNotBlank() }
                .take(2).joinToString("") { it.first().uppercase() }
            tvName.text = b.beneficiaryName
            tvDetails.text = "${b.bankName} · ${Format.maskedAccount(b.accountNumber)}"
            root.setOnClickListener { onEdit(b) }
            btnSend.setOnClickListener { onSend(b) }
            btnDelete.setOnClickListener { onDelete(b) }
            root.contentDescription = "${b.beneficiaryName}, ${b.bankName}, account ending ${b.accountNumber.takeLast(4)}"
        }
    }

    public override fun getItem(position: Int): BeneficiaryEntity = super.getItem(position)

    object Diff : DiffUtil.ItemCallback<BeneficiaryEntity>() {
        override fun areItemsTheSame(a: BeneficiaryEntity, b: BeneficiaryEntity) = a.beneficiaryId == b.beneficiaryId
        override fun areContentsTheSame(a: BeneficiaryEntity, b: BeneficiaryEntity) = a == b
    }
}
