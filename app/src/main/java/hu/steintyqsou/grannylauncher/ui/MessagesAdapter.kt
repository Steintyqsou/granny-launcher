package hu.steintyqsou.grannylauncher.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Message
import hu.steintyqsou.grannylauncher.databinding.ItemMessageBinding

class MessagesAdapter(
    private val mode: () -> PressMode,
    private val isUnread: (Message) -> Boolean,
    private val onOpen: (Message) -> Unit,
) : ListAdapter<Message, MessagesAdapter.Holder>(DIFF) {

    inner class Holder(val binding: ItemMessageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val message = getItem(position)
        holder.binding.from.text = message.from
        holder.binding.time.text = message.timeLabel
        holder.binding.preview.text = previewText(holder.itemView.context, message)
        // Az olvasatlan kartya vilagosabb: enelkul semmi nem kulonbozteti meg
        // az uj uzenetet a tegnapitol.
        holder.binding.card.setBackgroundResource(
            if (isUnread(message)) R.drawable.bg_row_msg else R.drawable.bg_row_msg_read
        )
        holder.binding.root.onPress(mode()) {
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) onOpen(getItem(index))
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Message>() {
            override fun areItemsTheSame(oldItem: Message, newItem: Message) =
                oldItem.key == newItem.key
            override fun areContentsTheSame(oldItem: Message, newItem: Message) = oldItem == newItem
        }
    }
}
