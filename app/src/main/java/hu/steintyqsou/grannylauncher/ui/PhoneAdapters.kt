package hu.steintyqsou.grannylauncher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.CallLogGrouping
import hu.steintyqsou.grannylauncher.core.CallLogRow
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.core.Hyphenation
import hu.steintyqsou.grannylauncher.data.LauncherPreferences
import hu.steintyqsou.grannylauncher.databinding.ItemCallLogBinding
import hu.steintyqsou.grannylauncher.databinding.ItemContactBinding
import hu.steintyqsou.grannylauncher.databinding.ItemFavoriteBinding

/**
 * A kattintás helyét a kötés pillanata helyett a kattintás pillanatában kérdezzük
 * le ([RecyclerView.ViewHolder.bindingAdapterPosition]) — szűréskor a `position`
 * paraméter már mást jelentene, és rossz embert hívna fel.
 */
private inline fun <T> RecyclerView.ViewHolder.onRowPress(
    root: View,
    mode: PressMode,
    crossinline item: (Int) -> T,
    crossinline action: (T) -> Unit,
) {
    root.onPress(mode) {
        val index = bindingAdapterPosition
        if (index != RecyclerView.NO_POSITION) action(item(index))
    }
}

/**
 * Egy kedvenc a listában, a piros pöttyel EGYÜTT.
 *
 * A pötty azért része az elemnek, és nem külön lekérdezés: a `DiffUtil` csak
 * azt látja, amit átadunk neki. Kívülről számolva a sor akkor sem rajzolódna
 * újra, amikor a hívás elintézetté vált — a pötty ott maradt volna örökre.
 */
data class FavoriteRow(val contact: Contact, val unseenMissed: Boolean)

class FavoritesAdapter(
    private val mode: () -> PressMode,
    private val onCall: (Contact) -> Unit,
) : ListAdapter<FavoriteRow, FavoritesAdapter.Holder>(FAVORITE_DIFF) {

    inner class Holder(val binding: ItemFavoriteBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemFavoriteBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        holder.binding.name.text = wrappable(row.contact.name, holder.itemView.context)
        holder.binding.avatar.text = row.contact.initial
        holder.binding.missedDot.visibility = if (row.unseenMissed) View.VISIBLE else View.GONE
        holder.onRowPress(holder.binding.root, mode(), { getItem(it).contact }, onCall)
    }
}

private val FAVORITE_DIFF = object : DiffUtil.ItemCallback<FavoriteRow>() {
    override fun areItemsTheSame(oldItem: FavoriteRow, newItem: FavoriteRow) =
        oldItem.contact.number == newItem.contact.number

    override fun areContentsTheSame(oldItem: FavoriteRow, newItem: FavoriteRow) = oldItem == newItem
}

/** Mit tud egy névjegy-sor: hívni, admin módban szerkeszteni, vagy kedvencet jelölni. */
enum class ContactRowMode { CALL, ADMIN, PICK_FAVORITE }

class ContactsAdapter(
    private val mode: () -> PressMode,
    private val rowMode: ContactRowMode,
    private val onCall: (Contact) -> Unit,
    private val onEdit: (Contact) -> Unit = {},
    private val onDelete: (Contact) -> Unit = {},
) : ListAdapter<Contact, ContactsAdapter.Holder>(CONTACT_DIFF) {

    inner class Holder(val binding: ItemContactBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemContactBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val contact = getItem(position)
        val b = holder.binding
        b.name.text = wrappable(contact.name, b.root.context)
        b.avatar.text = contact.initial

        val admin = rowMode == ContactRowMode.ADMIN
        val pick = rowMode == ContactRowMode.PICK_FAVORITE
        // Admin modban a ket gomb a nev helyet venne el; az avatar enged.
        b.avatar.visibility = if (admin) View.GONE else View.VISIBLE
        b.callLabel.visibility = if (rowMode == ContactRowMode.CALL) View.VISIBLE else View.GONE
        b.edit.visibility = if (admin) View.VISIBLE else View.GONE
        b.delete.visibility = if (admin) View.VISIBLE else View.GONE
        b.star.visibility = if (pick) View.VISIBLE else View.GONE
        b.star.text = if (contact.starred) STAR_ON else STAR_OFF

        // A szerkeszto gombok a gondozoe: sima koppintas, a nagyi nyomvatartas-
        // modjatol fuggetlenul.
        holder.onRowPress(b.edit, PressMode.TAP, ::getItem, onEdit)
        holder.onRowPress(b.delete, PressMode.TAP, ::getItem, onDelete)
        holder.onRowPress(b.root, if (pick) PressMode.TAP else mode(), ::getItem, onCall)
    }

    private companion object {
        const val STAR_ON = "★"
        const val STAR_OFF = "☆"
    }
}

class CallLogAdapter(
    private val mode: () -> PressMode,
    private val onCall: (CallLogRow) -> Unit,
) : ListAdapter<CallLogRow, CallLogAdapter.Holder>(LOG_DIFF) {

    inner class Holder(val binding: ItemCallLogBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCallLogBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val context = holder.itemView.context
        holder.binding.name.text = row.name
        holder.binding.kind.text = CallLogGrouping.describe(row, LauncherPreferences(context).appLanguage())
        holder.binding.time.text = row.timeLabel
        holder.binding.arrow.text = CallLogGrouping.arrow(row)
        holder.binding.arrow.setTextColor(
            context.getColor(
                when {
                    row.missed -> R.color.sos
                    row.direction == hu.steintyqsou.grannylauncher.core.CallDirection.INCOMING -> R.color.phone
                    else -> R.color.text_secondary
                }
            )
        )
        holder.onRowPress(holder.binding.root, mode(), ::getItem, onCall)
    }
}

/**
 * Lágy elválasztójel a hosszú szavakba. A 36sp-s névnél egyetlen hosszú vezetéknév
 * kilógna a gombból, és a végét levágná a `…` — a jel csak akkor látszik, ha
 * tényleg tördelni kell.
 */
private fun wrappable(name: String, context: android.content.Context): String {
    // Az elvalasztas magyar szabaly szerint megy: mas nyelven rossz helyen vagna.
    if (LauncherPreferences(context).appLanguage() != hu.steintyqsou.grannylauncher.core.AppLanguage.HU) return name
    return wrappableHu(name)
}

private fun wrappableHu(name: String): String =
    name.split(' ').joinToString(" ") { szo ->
        if (szo.length >= HYPHENATE_FROM) Hyphenation.hyphenate(szo) else szo
    }

/** Ennél rövidebb szó úgyis kifér; fölöslegesen nem nyúlunk hozzá. */
private const val HYPHENATE_FROM = 9

private val CONTACT_DIFF = object : DiffUtil.ItemCallback<Contact>() {
    override fun areItemsTheSame(oldItem: Contact, newItem: Contact) =
        oldItem.number == newItem.number
    override fun areContentsTheSame(oldItem: Contact, newItem: Contact) = oldItem == newItem
}

private val LOG_DIFF = object : DiffUtil.ItemCallback<CallLogRow>() {
    // A nev+ido par az azonossag: ugyanaz a hivo ugyanabban a percben egy sor.
    override fun areItemsTheSame(oldItem: CallLogRow, newItem: CallLogRow) =
        oldItem.name == newItem.name && oldItem.timeLabel == newItem.timeLabel
    override fun areContentsTheSame(oldItem: CallLogRow, newItem: CallLogRow) = oldItem == newItem
}
