package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.HomeLayouts
import hu.steintyqsou.grannylauncher.core.HomeTile
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.TileColor
import hu.steintyqsou.grannylauncher.core.TileWidth
import hu.steintyqsou.grannylauncher.databinding.FragmentSettingsBinding
import hu.steintyqsou.grannylauncher.guard.AppAccess

/**
 * Egy csempe szerkesztése: felirat, méret, szín, törlés. A szín egy szűk,
 * erős kontrasztú palettából választható (lásd [TileColor]).
 */
class TileEditFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val host get() = requireActivity() as MainActivity
    private lateinit var arrows: ScrollArrows

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(R.string.tile_title)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        binding.back.root.onPress(host.pressMode) { host.goBack(Screen.TILE_EDIT.backTarget()) }
        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)
        arrows.bindTo(binding.scroller, true)

        setFragmentResultListener(REQ_LABEL) { _, bundle ->
            val text = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            update { it.copy(label = text) }
        }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun tile(): HomeTile? {
        val id = host.editingTileId ?: return null
        return host.preferences.homeLayout.tiles.firstOrNull { it.id == id }
    }

    private fun update(transform: (HomeTile) -> HomeTile) {
        val current = tile() ?: return
        host.preferences.homeLayout = HomeLayouts.upsert(host.preferences.homeLayout, transform(current))
        AppAccess.reload(requireContext())
        render()
    }

    private fun render() {
        val b = _binding ?: return
        val tile = tile()
        if (tile == null) {
            // A csempe kozben eltunt (torles, folyamat-ujrainditas): vissza a listahoz.
            host.show(Screen.HOME_EDIT)
            return
        }
        val ctx = requireContext()
        val label = TileStyle.label(ctx, tile)
        val width = getString(if (tile.width == TileWidth.HALF) R.string.edit_width_half else R.string.edit_width_full)

        val rows = mutableListOf<SettingRow>(
            SettingRow.Navigate(getString(R.string.tile_label, label), "") {
                host.showTextInput(
                    requestKey = REQ_LABEL,
                    title = getString(R.string.tile_label_input),
                    initial = tile.label.ifBlank { label },
                    layout = Keyboard.Layout.LETTERS,
                    maxLength = MAX_LABEL,
                )
            },
            SettingRow.Action(getString(R.string.tile_width, width)) {
                update { it.copy(width = if (it.width == TileWidth.FULL) TileWidth.HALF else TileWidth.FULL) }
            },
        )
        TileColor.values().forEach { color ->
            val mark = if (color == tile.color) "✓  " else "     "
            rows += SettingRow.Action(mark + getString(R.string.tile_color) + ": " + TileStyle.colorName(ctx, color)) {
                update { it.copy(color = color) }
            }
        }
        rows += SettingRow.Action(getString(R.string.tile_delete), danger = true) {
            AlertDialog.Builder(ctx, R.style.LauncherDialog)
                .setMessage(R.string.tile_delete_confirm)
                .setPositiveButton(R.string.ok) { _, _ ->
                    host.preferences.homeLayout = HomeLayouts.remove(host.preferences.homeLayout, tile.id)
                    AppAccess.reload(ctx)
                    host.show(Screen.HOME_EDIT)
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        b.items.bindSettings(rows, PressMode.TAP)

        // A szin elonezete a cimsoron: a gondozo latja, milyen lesz a gomb.
        b.hint.visibility = View.VISIBLE
        b.hint.text = label
        b.hint.setTextColor(TileStyle.accent(tile.color))
        b.hint.textSize = 30f
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val REQ_LABEL = "tile_label"
        const val MAX_LABEL = 24
    }
}
