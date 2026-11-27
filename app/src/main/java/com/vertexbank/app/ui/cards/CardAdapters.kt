package com.vertexbank.app.ui.cards

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.vertexbank.app.R
import com.vertexbank.app.data.local.entity.CardWithAccount
import com.vertexbank.app.databinding.ItemCardApplicationBinding
import com.vertexbank.app.databinding.ItemCardBinding
import com.vertexbank.app.util.Format

class CardAdapter(
    private val onFreezeChanged: (CardWithAccount, Boolean) -> Unit
) : ListAdapter<CardWithAccount, CardAdapter.Holder>(Diff) {

    var holderName: String = ""
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            if (field != value) { field = value; notifyDataSetChanged() }
        }

    class Holder(val binding: ItemCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val card = item.card
        val frozen = card.status == "BLOCKED"
        with(holder.binding) {
            cardFace.clipToOutline = true // keep the "FROZEN" overlay inside the rounded corners
            cardFace.setBackgroundResource(if (card.cardType == "CREDIT") R.drawable.bg_card_credit else R.drawable.bg_card_debit)
            tvCardType.text = card.cardType
            tvCardNumber.text = Format.maskedCard(card.cardNumber)
            tvHolder.text = holderName
            tvExpiry.text = Format.cardExpiry(card.expiryDate)
            tvFrozen.isVisible = frozen
            tvLinked.text = root.context.getString(
                R.string.card_linked,
                "${Format.accountType(item.account.accountType)} ${Format.maskedAccount(item.account.accountNumber)}"
            )
            // Remove the listener before changing the checked state to avoid a feedback loop.
            switchFreeze.setOnCheckedChangeListener(null)
            switchFreeze.isChecked = frozen
            switchFreeze.setOnCheckedChangeListener { _, checked -> onFreezeChanged(item, checked) }
            cardFace.contentDescription = "${card.cardType} card ending ${card.cardNumber.takeLast(4)}" +
                if (frozen) ", frozen" else ""
        }
    }

    object Diff : DiffUtil.ItemCallback<CardWithAccount>() {
        override fun areItemsTheSame(a: CardWithAccount, b: CardWithAccount) = a.card.cardId == b.card.cardId
        override fun areContentsTheSame(a: CardWithAccount, b: CardWithAccount) = a == b
    }
}

class ApplicationAdapter(
    private val showApprove: Boolean,
    private val onCancel: (ApplicationItem) -> Unit,
    private val onApprove: (ApplicationItem) -> Unit
) : ListAdapter<ApplicationItem, ApplicationAdapter.Holder>(Diff) {

    class Holder(val binding: ItemCardApplicationBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCardApplicationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            val type = item.app.cardType.lowercase().replaceFirstChar(Char::uppercase)
            tvTitle.text = "$type card · ${item.accountLabel}"
            tvSubtitle.text = root.context.getString(R.string.application_pending, Format.date(item.app.appliedAt))
            btnApprove.isVisible = showApprove
            btnCancel.setOnClickListener { onCancel(item) }
            btnApprove.setOnClickListener { onApprove(item) }
        }
    }

    object Diff : DiffUtil.ItemCallback<ApplicationItem>() {
        override fun areItemsTheSame(a: ApplicationItem, b: ApplicationItem) = a.app.applicationId == b.app.applicationId
        override fun areContentsTheSame(a: ApplicationItem, b: ApplicationItem) = a == b
    }
}
