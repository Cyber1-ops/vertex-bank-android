package com.vertexbank.app.ui.transactions

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.vertexbank.app.R
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.databinding.ItemTransactionBinding
import com.vertexbank.app.util.Format

enum class Direction { IN, OUT, INTERNAL }

/** What one row of the transaction list shows (prepared by the ViewModel). */
data class TransactionItem(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountText: String,
    val direction: Direction
)

object TransactionMapper {
    /**
     * @param perspective the account ids the list is seen from (all user accounts on the
     *        dashboard, one account on the account screen). Decides money in vs. money out.
     */
    fun map(
        list: List<TransactionEntity>,
        perspective: Set<Long>,
        accounts: Map<Long, AccountEntity>
    ): List<TransactionItem> = list.map { tx ->
        val fromMine = tx.fromAccountId != null && tx.fromAccountId in perspective
        val toMine = tx.toAccountId != null && tx.toAccountId in perspective
        val direction = when {
            fromMine && toMine -> Direction.INTERNAL
            toMine -> Direction.IN
            else -> Direction.OUT
        }
        val currencyAccount = accounts[if (toMine) tx.toAccountId else tx.fromAccountId]
            ?: accounts[tx.toAccountId] ?: accounts[tx.fromAccountId]
        val currency = currencyAccount?.currency ?: "AED"
        val kind = if (tx.transactionType == "DEPOSIT") "Deposit" else "Transfer"
        val title = tx.description?.takeIf { it.isNotBlank() } ?: kind
        val extra = if (direction == Direction.INTERNAL) " · Between your accounts" else ""
        TransactionItem(
            id = tx.transactionId,
            title = title,
            subtitle = "$kind · ${Format.dateTime(tx.timestamp)}$extra",
            amountText = when (direction) {
                Direction.IN -> Format.signedMoney(tx.amount, currency, incoming = true)
                Direction.OUT -> Format.signedMoney(tx.amount, currency, incoming = false)
                Direction.INTERNAL -> Format.money(tx.amount, currency)
            },
            direction = direction
        )
    }
}

class TransactionAdapter : ListAdapter<TransactionItem, TransactionAdapter.Holder>(Diff) {

    class Holder(val binding: ItemTransactionBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvTitle.text = item.title
            tvSubtitle.text = item.subtitle
            tvAmount.text = item.amountText
            val (icon, fg, bg) = when (item.direction) {
                Direction.IN -> Triple(R.drawable.ic_arrow_down, R.color.vb_success, R.color.vb_success_container)
                Direction.OUT -> Triple(R.drawable.ic_arrow_up, R.color.vb_danger, R.color.vb_danger_container)
                Direction.INTERNAL -> Triple(R.drawable.ic_swap_vert, R.color.vb_on_primary_container, R.color.vb_primary_container)
            }
            ivIcon.setImageResource(icon)
            ivIcon.imageTintList = ContextCompat.getColorStateList(ctx, fg)
            ivIcon.backgroundTintList = ContextCompat.getColorStateList(ctx, bg)
            tvAmount.setTextColor(
                ContextCompat.getColor(ctx, if (item.direction == Direction.INTERNAL) R.color.vb_on_surface else fg)
            )
            root.contentDescription = "${item.title}, ${item.amountText}, ${item.subtitle}"
        }
    }

    object Diff : DiffUtil.ItemCallback<TransactionItem>() {
        override fun areItemsTheSame(a: TransactionItem, b: TransactionItem) = a.id == b.id
        override fun areContentsTheSame(a: TransactionItem, b: TransactionItem) = a == b
    }
}
