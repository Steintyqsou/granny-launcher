package hu.steintyqsou.grannylauncher.ui

import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.core.HomeLayout
import hu.steintyqsou.grannylauncher.core.HomeLayouts
import hu.steintyqsou.grannylauncher.core.HomeTile
import hu.steintyqsou.grannylauncher.core.TileKind
import hu.steintyqsou.grannylauncher.core.TileWidth
import hu.steintyqsou.grannylauncher.databinding.FragmentHomeEditBinding
import hu.steintyqsou.grannylauncher.databinding.ItemSettingBinding
import hu.steintyqsou.grannylauncher.guard.AppAccess

/**
 * A kezdőlap szerkesztője — csak a gondozónak, PIN után.
 *
 * A csempék sorrendje húzással állítható (hosszan nyomva megfogni, utána
 * húzni, vagy a ≡ fogantyúnál azonnal). Koppintásra a csempe szerkesztője
 * nyílik. Minden változás azonnal mentődik, és az őrző fehérlistája is
 * frissül — egy frissen felvett app így már az első megnyitáskor nyílik.
 */
class HomeEditFragment : Fragment() {

    private var _binding: FragmentHomeEditBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private lateinit var layout: HomeLayout
    private lateinit var adapter: EditAdapter
    private lateinit var arrows: ScrollArrows
    private lateinit var touchHelper: ItemTouchHelper

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(R.string.edit_title)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        binding.back.root.onPress(host.pressMode) { host.goBack(Screen.HOME_EDIT.backTarget()) }

        layout = host.preferences.homeLayout
        adapter = EditAdapter()
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter

        touchHelper = ItemTouchHelper(object : ItemTouchHelper.Callback() {
            override fun getMovementFlags(rv: RecyclerView, vh: RecyclerView.ViewHolder): Int =
                if (vh is TileHolder) makeMovementFlags(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) else 0

            override fun canDropOver(rv: RecyclerView, current: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) =
                target is TileHolder

            override fun onMove(rv: RecyclerView, from: RecyclerView.ViewHolder, to: RecyclerView.ViewHolder): Boolean {
                val a = from.bindingAdapterPosition
                val b = to.bindingAdapterPosition
                if (a !in layout.tiles.indices || b !in layout.tiles.indices) return false
                layout = HomeLayouts.move(layout, a, b)
                adapter.notifyItemMoved(a, b)
                return true
            }

            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(rv, vh)
                save()
                // A sorrend valtozasa a "fel szeles" parokat is atrendezheti.
                adapter.notifyDataSetChanged()
            }

            override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) = Unit
            override fun isLongPressDragEnabled() = true
        })
        touchHelper.attachToRecyclerView(binding.list)

        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)
        arrows.bindTo(binding.list, true)
    }

    override fun onResume() {
        super.onResume()
        layout = host.preferences.homeLayout
        adapter.notifyDataSetChanged()
    }

    private fun save() {
        host.preferences.homeLayout = layout
        AppAccess.reload(requireContext())
    }

    // --- muveletek ----------------------------------------------------------

    private data class Action(val title: String, val subtitle: String = "", val danger: Boolean = false, val run: () -> Unit)

    private fun actions(): List<Action> = listOf(
        Action(getString(R.string.edit_add)) { showAddMenu() },
        Action(getString(R.string.edit_rows, layout.rowsPerPage)) {
            val next = if (layout.rowsPerPage >= HomeLayout.MAX_ROWS) HomeLayout.MIN_ROWS else layout.rowsPerPage + 1
            layout = layout.copy(rowsPerPage = next)
            save()
            adapter.notifyDataSetChanged()
        },
        Action(getString(R.string.edit_allowed), getString(R.string.apps_allowed_hint)) {
            host.show(Screen.APPS_ALLOWED)
        },
        Action(getString(R.string.edit_reset), danger = true) {
            AlertDialog.Builder(requireContext(), R.style.LauncherDialog)
                .setMessage(R.string.edit_reset_confirm)
                .setPositiveButton(R.string.ok) { _, _ ->
                    layout = HomeLayouts.DEFAULT
                    save()
                    adapter.notifyDataSetChanged()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        },
    )

    private fun showAddMenu() {
        val ctx = requireContext()
        val missing = HomeLayouts.missingSingletons(layout)
        val labels = missing.map { TileStyle.label(ctx, HomeTile("x", it)) } +
            getString(R.string.tile_add_app) + getString(R.string.tile_add_contact)
        AlertDialog.Builder(ctx, R.style.LauncherDialog)
            .setTitle(R.string.tile_add_title)
            .setItems(labels.toTypedArray()) { _, which ->
                when {
                    which < missing.size -> {
                        val kind = missing[which]
                        layout = HomeLayouts.upsert(layout, HomeTile(HomeLayouts.newId(layout, kind.name.lowercase()), kind))
                        save()
                        adapter.notifyDataSetChanged()
                    }
                    which == missing.size -> host.show(Screen.APPS_PICK)
                    else -> pickContact()
                }
            }
            .show()
    }

    /** Gyorshívó: a kedvencek elöl, utánuk mindenki — mint az automatikus fogadásnál. */
    private fun pickContact() {
        val people: List<Contact> = (viewModel.favorites.value.orEmpty() + viewModel.contacts.value.orEmpty())
            .filter { it.number.isNotBlank() }
            .distinctBy { it.name + "|" + it.number }
        if (people.isEmpty()) return
        AlertDialog.Builder(requireContext(), R.style.LauncherDialog)
            .setTitle(R.string.tile_contact_pick)
            .setItems(people.map { "${it.name}  ·  ${it.number}" }.toTypedArray()) { _, which ->
                val c = people[which]
                layout = HomeLayouts.upsert(
                    layout,
                    HomeTile(
                        id = HomeLayouts.newId(layout, "call"),
                        kind = TileKind.CALL_CONTACT,
                        label = c.name,
                        number = c.number,
                    ),
                )
                save()
                adapter.notifyDataSetChanged()
            }
            .show()
    }

    // --- lista ------------------------------------------------------------------

    private class TileHolder(val view: LinearLayout) : RecyclerView.ViewHolder(view)
    private class ActionHolder(val binding: ItemSettingBinding) : RecyclerView.ViewHolder(binding.root)

    private inner class EditAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        override fun getItemCount() = layout.tiles.size + actions().size

        override fun getItemViewType(position: Int) = if (position < layout.tiles.size) 0 else 1

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder =
            if (viewType == 0) TileHolder(tileRow(parent)) else
                ActionHolder(ItemSettingBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (holder) {
                is TileHolder -> bindTile(holder, layout.tiles[position])
                is ActionHolder -> {
                    val a = actions()[position - layout.tiles.size]
                    holder.binding.settingTitle.text = a.title
                    holder.binding.settingSubtitle.text = a.subtitle
                    holder.binding.settingSubtitle.visibility = if (a.subtitle.isEmpty()) View.GONE else View.VISIBLE
                    holder.binding.settingPill.visibility = View.GONE
                    holder.binding.settingChevron.visibility = View.GONE
                    if (a.danger) {
                        holder.binding.root.setBackgroundResource(R.drawable.bg_danger)
                        holder.binding.settingTitle.setTextColor(requireContext().getColor(R.color.sos_soft))
                    } else {
                        holder.binding.root.setBackgroundResource(R.drawable.bg_row)
                        holder.binding.settingTitle.setTextColor(requireContext().getColor(R.color.text_soft))
                    }
                    holder.binding.root.setOnClickListener { a.run() }
                }
            }
        }
    }

    private fun tileRow(parent: ViewGroup): LinearLayout {
        val ctx = parent.context
        val d = resources.displayMetrics.density
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = (88 * d).toInt()
            val p = (14 * d).toInt()
            setPadding(p, p, p, p)
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (10 * d).toInt()
            }
            val iconSize = (60 * d).toInt()
            addView(FrameLayout(ctx).apply { id = R.id.edit_icon }, LinearLayout.LayoutParams(iconSize, iconSize))
            addView(
                LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(TextView(ctx).apply {
                        id = R.id.edit_label
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                        typeface = android.graphics.Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    })
                    addView(TextView(ctx).apply {
                        id = R.id.edit_sub
                        setTextColor(ctx.getColor(R.color.text_secondary))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    })
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (16 * d).toInt()
                },
            )
            addView(TextView(ctx).apply {
                id = R.id.edit_handle
                text = "≡"
                setTextColor(ctx.getColor(R.color.text_secondary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
                gravity = Gravity.CENTER
                minWidth = (64 * d).toInt()
            })
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun bindTile(holder: TileHolder, tile: HomeTile) {
        val ctx = requireContext()
        val v = holder.view
        v.background = TileStyle.background(ctx, tile.color)
        v.findViewById<TextView>(R.id.edit_label).text = TileStyle.label(ctx, tile)
        val width = getString(if (tile.width == TileWidth.HALF) R.string.edit_width_half else R.string.edit_width_full)
        v.findViewById<TextView>(R.id.edit_sub).text =
            if (tile.kind == TileKind.APP && !AppAccess.isInstalled(ctx, tile.packageName)) {
                "$width · ${getString(R.string.app_launch_failed)}"
            } else {
                width
            }

        val box = v.findViewById<FrameLayout>(R.id.edit_icon)
        box.removeAllViews()
        val icon: View = if (tile.kind == TileKind.APP) {
            ImageView(ctx).apply { setImageDrawable(AppAccess.icon(ctx, tile.packageName)) }
        } else {
            val res = TileStyle.iconRes(tile.kind)
            if (res != null) {
                ImageView(ctx).apply {
                    setImageResource(res)
                    background = TileStyle.circle(tile.color)
                    val p = (12 * resources.displayMetrics.density).toInt()
                    setPadding(p, p, p, p)
                }
            } else {
                TextView(ctx).apply {
                    setText(R.string.sos_badge)
                    gravity = Gravity.CENTER
                    setTextColor(Color.BLACK)
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    background = TileStyle.circle(tile.color)
                }
            }
        }
        box.addView(icon, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        v.setOnClickListener {
            host.editingTileId = tile.id
            host.show(Screen.TILE_EDIT)
        }
        // A fogantyu azonnal fog, hosszu nyomas nelkul.
        v.findViewById<View>(R.id.edit_handle).setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) touchHelper.startDrag(holder)
            false
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
