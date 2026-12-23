package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.HomeLayouts
import hu.steintyqsou.grannylauncher.core.HomeTile
import hu.steintyqsou.grannylauncher.core.TileKind
import hu.steintyqsou.grannylauncher.databinding.FragmentSettingsBinding
import hu.steintyqsou.grannylauncher.guard.AppAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A telepített alkalmazások listája, két szerepben:
 *  - [Screen.APPS_PICK]: egy app felvétele csempeként a kezdőlapra;
 *  - [Screen.APPS_ALLOWED]: a csempe nélkül engedélyezett appok ki-be kapcsolása.
 *
 * A Beállítások, a csomagtelepítő és a többi kezdőképernyő fel sem kerül a
 * listára (lásd [hu.steintyqsou.grannylauncher.core.AppWhitelist.FORBIDDEN]).
 */
class AppsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private val host get() = requireActivity() as MainActivity
    private lateinit var arrows: ScrollArrows

    private var apps: List<AppAccess.InstalledApp> = emptyList()

    private val pickMode: Boolean get() = host.activeScreen == Screen.APPS_PICK

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(if (pickMode) R.string.apps_pick_title else R.string.apps_allowed_title)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        binding.back.root.onPress(host.pressMode) { host.goBack(Screen.HOME_EDIT) }
        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)
        arrows.bindTo(binding.scroller, true)
        if (!pickMode) {
            binding.hint.visibility = View.VISIBLE
            binding.hint.setText(R.string.apps_allowed_hint)
        }

        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            apps = withContext(Dispatchers.IO) { AppAccess.installedApps(ctx) }
            render()
        }
    }

    private fun render() {
        val b = _binding ?: return
        val prefs = host.preferences
        val layout = prefs.homeLayout
        val onHome = HomeLayouts.appPackages(layout)
        val extra = prefs.extraAllowedApps

        if (apps.isEmpty()) {
            b.items.bindSettings(listOf(SettingRow.Action(getString(R.string.apps_none)) {}), PressMode.TAP)
            return
        }

        val rows = apps.map { app ->
            if (pickMode) {
                SettingRow.Action(
                    app.label,
                    if (app.packageName in onHome) getString(R.string.apps_on_home) else "",
                ) {
                    val current = prefs.homeLayout
                    prefs.homeLayout = HomeLayouts.upsert(
                        current,
                        HomeTile(
                            id = HomeLayouts.newId(current, "app"),
                            kind = TileKind.APP,
                            packageName = app.packageName,
                            activityName = app.activityName,
                        ),
                    )
                    AppAccess.reload(requireContext())
                    host.show(Screen.HOME_EDIT)
                }
            } else {
                val home = app.packageName in onHome
                SettingRow.Toggle(
                    app.label,
                    if (home) getString(R.string.apps_on_home) else "",
                    on = home || app.packageName in extra,
                ) {
                    // A kezdolapon levo app mindig engedelyezett - a kapcsoloja nem
                    // vonhatja vissza, kulonben a gomb "nem mukodne".
                    if (!home) {
                        val now = prefs.extraAllowedApps
                        prefs.extraAllowedApps =
                            if (app.packageName in now) now - app.packageName else now + app.packageName
                        AppAccess.reload(requireContext())
                        render()
                    }
                }
            }
        }
        b.items.bindSettings(rows, PressMode.TAP)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
