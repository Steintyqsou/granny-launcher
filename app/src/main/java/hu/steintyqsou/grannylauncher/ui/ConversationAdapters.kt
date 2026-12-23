package hu.steintyqsou.grannylauncher.ui

import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Conversation
import hu.steintyqsou.grannylauncher.core.Message
import hu.steintyqsou.grannylauncher.databinding.ItemChatMessageBinding
import hu.steintyqsou.grannylauncher.databinding.ItemConversationBinding

/** Az előnézet szövege: képes üzenetnél, ha nincs mellette szöveg, „📷 Kép". */
fun previewText(context: android.content.Context, message: Message): String =
    message.text.ifBlank { if (message.hasImage) context.getString(R.string.messages_photo) else "" }

/** A csevegések listája: kivel van üzenetváltás. */
class ConversationAdapter(
    private val mode: () -> PressMode,
    private val onOpen: (Conversation) -> Unit,
) : ListAdapter<Conversation, ConversationAdapter.Holder>(DIFF) {

    inner class Holder(val binding: ItemConversationBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemConversationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val chat = getItem(position)
        holder.binding.title.text = chat.title
        holder.binding.avatar.text = chat.title.firstOrNull()?.uppercase() ?: "?"
        holder.binding.time.text = chat.lastMessage.timeLabel
        // A sajat uzenetet is elonezetkent mutatjuk, de jelezzuk, hogy a mienk.
        holder.binding.preview.text =
            if (chat.lastMessage.outgoing) {
                holder.itemView.context.getString(R.string.messages_you, previewText(holder.itemView.context, chat.lastMessage))
            } else {
                previewText(holder.itemView.context, chat.lastMessage)
            }
        holder.binding.unreadBadge.setCount(chat.unreadCount)
        holder.binding.card.setBackgroundResource(
            if (chat.hasUnread) R.drawable.bg_row_msg else R.drawable.bg_row_msg_read
        )
        holder.binding.root.onPress(mode()) {
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) onOpen(getItem(index))
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Conversation>() {
            override fun areItemsTheSame(oldItem: Conversation, newItem: Conversation) =
                oldItem.key == newItem.key
            override fun areContentsTheSame(oldItem: Conversation, newItem: Conversation) =
                oldItem == newItem
        }
    }
}

/**
 * Egy beszélgetés üzenetei.
 *
 * A saját üzenet jobbra és kékben, a kapott balra és szürkében — a nagyi ránézésre
 * lássa, ki mit írt, olvasás nélkül is.
 */
class ChatAdapter : ListAdapter<Message, ChatAdapter.Holder>(DIFF) {

    class Holder(val binding: ItemChatMessageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemChatMessageBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val message = getItem(position)
        val context = holder.itemView.context

        holder.binding.bubble.text = message.text
        // Csak kep, szoveg nelkul: ures buborek helyett semmi.
        holder.binding.bubble.visibility = if (message.text.isBlank()) View.GONE else View.VISIBLE
        holder.binding.time.text = message.timeLabel
        val image = message.imageUri
        holder.binding.image.visibility = if (image != null) View.VISIBLE else View.GONE
        if (image != null) {
            val side = context.resources.getDimensionPixelSize(R.dimen.chat_image_size)
            ImageLoader.image(holder.binding.image, image, side)
        }
        holder.binding.bubble.setBackgroundResource(
            if (message.outgoing) R.drawable.bg_bubble_out else R.drawable.bg_bubble_in
        )
        holder.binding.bubble.setTextColor(
            context.getColor(if (message.outgoing) R.color.text_primary else R.color.text_body)
        )

        val gravity = if (message.outgoing) Gravity.END else Gravity.START
        (holder.binding.root as LinearLayout).gravity = gravity
        holder.binding.image.layoutParams =
            (holder.binding.image.layoutParams as LinearLayout.LayoutParams).apply {
                this.gravity = gravity
            }
        holder.binding.time.layoutParams =
            (holder.binding.time.layoutParams as LinearLayout.LayoutParams).apply {
                this.gravity = gravity
            }
        holder.binding.root.visibility = View.VISIBLE
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Message>() {
            override fun areItemsTheSame(oldItem: Message, newItem: Message) =
                oldItem.key == newItem.key && oldItem.direction == newItem.direction
            override fun areContentsTheSame(oldItem: Message, newItem: Message) = oldItem == newItem
        }
    }
}
