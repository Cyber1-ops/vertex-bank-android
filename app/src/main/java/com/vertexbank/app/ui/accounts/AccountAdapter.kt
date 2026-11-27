package com.vertexbank.app.ui.accounts

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.databinding.ItemAccountBinding
import com.vertexbank.app.util.Format

class AccountAdapter(
    private val onClick: (AccountEntity) -> Unit
) : ListAdapter<AccountEntity, AccountAdapter.Holder>(Diff) {

    class Holder(val binding: ItemAccountBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemAccountBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val account = getItem(position)
        with(holder.binding) {
            tvType.text = "${Format.accountType(account.accountType)} account"
            tvNumber.text = Format.maskedAccount(account.accountNumber)
            tvBalance.text = Format.money(account.balance, account.currency)
            tvCurrency.text = "${account.currency} · ${account.status}"
            root.setOnClickListener { onClick(account) }
            root.contentDescription =
                "${tvType.text}, ending ${account.accountNumber.takeLast(4)}, balance ${tvBalance.text}"
        }
    }

    object Diff : DiffUtil.ItemCallback<AccountEntity>() {
        override fun areItemsTheSame(a: AccountEntity, b: AccountEntity) = a.accountId == b.accountId
        override fun areContentsTheSame(a: AccountEntity, b: AccountEntity) = a == b
    }
}
