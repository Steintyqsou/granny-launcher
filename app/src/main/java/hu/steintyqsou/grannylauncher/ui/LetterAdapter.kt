package hu.steintyqsou.grannylauncher.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R

/** A betűrács. A második érték azt mondja meg, van-e mögötte névjegy. */
class LetterAdapter(
    private val mode: () -> PressMode,
    private val onPick: (String) -> Unit,
) : ListAdapter<Pair<String, Boolean>, LetterAdapter.Holder>(DIFF) {

    /**
     * Egy cella magassága képpontban. A design a rendelkezésre álló magasságot
     * osztja 11 sorra; ezt csak a lista tényleges mérete után tudjuk, ezért
     * kívülről állítja be a képernyő.
     *
     * Amíg 0, a layoutból jövő alapértelmezés érvényes — így a rács üres
     * méret mellett sem tűnik el.
     */
    var cellHeightPx: Int = 0
        set(value) {
            if (field != value) {
                field = value
                notifyDataSetChanged()
            }
        }

    class Holder(val view: TextView) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_letter, parent, false) as TextView
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val (letter, available) = getItem(position)
        val context = holder.view.context
        holder.view.text = letter
        if (cellHeightPx > 0) {
            holder.view.layoutParams = holder.view.layoutParams.apply { height = cellHeightPx }
        }

        // Az ures betu latszik, de nem kattinthato: kivenni a racsbol elcsusztatna
        // a tobbi betut, es a nagyi a megszokott helyen nem talalna meg oket.
        holder.view.setBackgroundResource(
            if (available) R.drawable.bg_letter else R.drawable.bg_letter_off
        )
        holder.view.setTextColor(
            context.getColor(if (available) R.color.text_primary else R.color.letter_off_text)
        )
        holder.view.isClickable = available
        if (available) {
            holder.view.onPress(mode()) { onPick(letter) }
        } else {
            holder.view.setOnTouchListener(null)
            holder.view.setOnClickListener(null)
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<Pair<String, Boolean>>() {
            override fun areItemsTheSame(
                oldItem: Pair<String, Boolean>,
                newItem: Pair<String, Boolean>,
            ) = oldItem.first == newItem.first

            override fun areContentsTheSame(
                oldItem: Pair<String, Boolean>,
                newItem: Pair<String, Boolean>,
            ) = oldItem == newItem
        }
    }
}
