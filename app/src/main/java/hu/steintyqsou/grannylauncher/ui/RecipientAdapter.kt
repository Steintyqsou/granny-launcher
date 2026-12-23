package hu.steintyqsou.grannylauncher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.databinding.ItemRecipientBinding

/**
 * Kinek küldjük az üzenetet.
 *
 * Az első sor mindig a kézi számbeírás — így a névjegyzékben nem szereplő
 * számra is lehet üzenni anélkül, hogy előbb fel kellene venni a névjegyek közé.
 */
sealed class Recipient {
    data class Manual(val label: String) : Recipient()
    data class Person(val contact: Contact) : Recipient()
}

class RecipientAdapter(
    private val mode: () -> PressMode,
    private val onPick: (Recipient) -> Unit,
) : ListAdapter<Recipient, RecipientAdapter.Holder>(DIFF) {

    inner class Holder(val binding: ItemRecipientBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemRecipientBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        when (val item = getItem(position)) {
            is Recipient.Manual -> {
                holder.binding.avatar.text = "＋"
                holder.binding.name.text = item.label
                holder.binding.number.visibility = View.GONE
            }
            is Recipient.Person -> {
                holder.binding.avatar.text = item.contact.initial
                holder.binding.name.text = item.contact.name
                holder.binding.number.text = item.contact.number
                holder.binding.number.visibility = View.VISIBLE
            }
        }
        holder.binding.root.onPress(mode()) {
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) onPick(getItem(index))
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Recipient>() {
            override fun areItemsTheSame(oldItem: Recipient, newItem: Recipient) = when {
                oldItem is Recipient.Manual && newItem is Recipient.Manual -> true
                oldItem is Recipient.Person && newItem is Recipient.Person ->
                    oldItem.contact.number == newItem.contact.number
                else -> false
            }

            override fun areContentsTheSame(oldItem: Recipient, newItem: Recipient) =
                oldItem == newItem
        }
    }
}
