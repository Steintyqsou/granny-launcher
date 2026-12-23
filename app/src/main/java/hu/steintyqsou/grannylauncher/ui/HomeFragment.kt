package hu.steintyqsou.grannylauncher.ui

import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.ClockFormat
import hu.steintyqsou.grannylauncher.core.HomeLayout
import hu.steintyqsou.grannylauncher.core.HomeLayouts
import hu.steintyqsou.grannylauncher.core.HomeTile
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.core.TileKind
import hu.steintyqsou.grannylauncher.core.TileWidth
import hu.steintyqsou.grannylauncher.databinding.FragmentHomeBinding
import hu.steintyqsou.grannylauncher.guard.AppAccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.TimeZone

/**
 * A kezdőlap: óra, dátum, és a gondozó által összeállított óriási csempék.
 *
 * A nagyi szemszögéből: egy oldalon legfeljebb 4 sor, soronként legfeljebb két
 * gomb, minden gomb egyszínű, vastag kerettel, nagy ikonnal és nagy betűvel. Ha
 * több gomb van, mint ami kifér, alul két nagy lapozó gomb jelenik meg — ujjal
 * húzni nem kell, és véletlen húzással sem tűnik el semmi. Visszatéréskor
 * mindig az első oldal látszik: ott van a Segítség.
 */
class HomeFragment : Fragment(), MainActivity.Refreshable {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private var torchOn = false
    private var page = 0
    private var layout: HomeLayout = HomeLayouts.DEFAULT

    /** A jelvények nézetei — a csempék újrarajzolása nélkül frissülnek. */
    private var missedBadge: TextView? = null
    private var unreadBadge: TextView? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.bridgeWarning.onPress(host.pressMode) { host.openWithPin(Screen.BRIDGE_WEB) }

        // 3 masodperces ora-nyomvatartas: rejtett admin-belepo. Rovidebb idovel
        // a nagyi veletlenul is eltalalna, es nem tudna, mit lat.
        HoldDetector.attach(binding.clock, MainActivity.ADMIN_HOLD_MS) { host.showPin() }

        viewModel.settings.observe(viewLifecycleOwner) { settings ->
            val mode = PressMode.of(settings)
            binding.gearButton.onPress(mode) { host.show(Screen.SETTINGS) }
            binding.editHomeButton.onPress(mode) { host.show(Screen.HOME_EDIT) }
            binding.lockButton.onPress(mode) { lockIntoLock() }
            binding.sleepButton.onPress(mode) { sleepScreen() }
            binding.exitHomeButton.onPress(mode) { exitToSystemLauncher() }
            binding.flashButton.onPress(mode) { toggleTorch() }
            binding.flashButton.visibility =
                if (settings.flashEnabled) View.VISIBLE else View.GONE
            binding.pagePrev.onPress(mode) { turnPage(-1) }
            binding.pageNext.onPress(mode) { turnPage(+1) }
            renderTiles()
        }

        viewModel.callLog.observe(viewLifecycleOwner) { render() }
        viewModel.unreadKeys.observe(viewLifecycleOwner) { render() }
        viewModel.messages.observe(viewLifecycleOwner) { render() }
        viewModel.locallyRead.observe(viewLifecycleOwner) { render() }

        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())

        // A repeatOnLifecycle a nezet elrejtesekor felfuggeszti az orat, es a
        // nezet elpusztitasakor lezarja - kulonben egy mar nem letezo bindingra irna.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val now = System.currentTimeMillis()
                    val zone = TimeZone.getDefault()
                    binding.clock.text = ClockFormat.time(now, zone)
                    binding.date.text = ClockFormat.date(now, zone, host.preferences.appLanguage())
                    delay(ClockFormat.millisUntilNextMinute(now))
                }
            }
        }
    }

    /** A híd jelzése háttérszálról jön: a fő szálon frissítünk. */
    private val bridgeListener: () -> Unit = { view?.post { showBridgeWarning() } }

    override fun onStart() {
        super.onStart()
        hu.steintyqsou.grannylauncher.radio.RadioHub.addBridgeListener(bridgeListener)
    }

    override fun onStop() {
        hu.steintyqsou.grannylauncher.radio.RadioHub.removeBridgeListener(bridgeListener)
        super.onStop()
    }

    /**
     * Gyári beállítású híd: amíg így marad, a kezdőlapon (a nagyinál is)
     * figyelmeztetés áll. Koppintásra PIN, utána a híd beállító oldala — a nagyi
     * így nem jut be a beállításokba.
     */
    private fun showBridgeWarning() {
        val b = _binding ?: return
        b.bridgeWarning.visibility =
            if (hu.steintyqsou.grannylauncher.radio.RadioHub.bridgeDefaults) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        showBridgeWarning()
        val admin = if (host.adminMode) View.VISIBLE else View.GONE
        binding.gearButton.visibility = admin
        binding.adminRow.visibility = admin
        // Admin modban a fogaskerek es a ket admin ikon foglalja a jobb szelet:
        // a negyzet ilyenkor eltunik, kulonben egymasra csusznanak.
        binding.sleepButton.visibility = if (host.adminMode) View.GONE else View.VISIBLE
        // Visszateres mindig az elso oldalra: ott a Segitseg, es a nagyi nem
        // keresgel egy "masik" kezdolapon.
        page = 0
        layout = host.preferences.homeLayout
        AppAccess.reload(requireContext())
        renderTiles()
        refresh()
    }

    /** A mentett kezdőlap újraolvasása (a bemutató csempét tett fel vagy vett le). */
    fun reloadLayout() {
        if (_binding == null) return
        layout = host.preferences.homeLayout
        renderTiles()
    }

    // --- csempek -------------------------------------------------------------

    private fun turnPage(delta: Int) {
        page += delta
        renderTiles()
    }

    private fun renderTiles() {
        val b = _binding ?: return
        val settings = viewModel.settings.value ?: LauncherSettings()
        val mode = PressMode.of(settings)

        val pages = HomeLayouts.pages(
            HomeLayouts.rows(HomeLayouts.visible(layout)),
            layout.rowsPerPage,
        )
        page = HomeLayouts.clampPage(page, pages.size)

        b.tileRows.removeAllViews()
        missedBadge = null
        unreadBadge = null
        val gap = resources.getDimensionPixelSize(R.dimen.home_gap)

        val rows = pages[page]
        if (rows.isEmpty()) {
            b.tileRows.addView(emptyHint())
        }
        // Az utolso, hianyos oldalon is ugyanakkora sorok, mint az elson: ha a
        // gombok oldalrol oldalra mas meretuek lennenek, a nagyi elbizonytalanodna.
        val slots = if (pages.size > 1) layout.rowsPerPage else rows.size
        for (i in 0 until slots.coerceAtLeast(rows.size)) {
            val rowView = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f,
                ).apply { topMargin = gap }
            }
            rows.getOrNull(i)?.forEachIndexed { index, tile ->
                val half = rows[i].size == 2
                rowView.addView(
                    tileView(tile, half, settings, mode),
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        if (index > 0) marginStart = gap
                    },
                )
            }
            b.tileRows.addView(rowView)
        }

        b.pageBar.visibility = if (pages.size > 1) View.VISIBLE else View.GONE
        b.pageLabel.text = getString(R.string.home_page_label, page + 1, pages.size)
        b.pagePrev.alpha = if (page > 0) 1f else 0.25f
        b.pagePrev.isEnabled = page > 0
        b.pageNext.alpha = if (page < pages.size - 1) 1f else 0.25f
        b.pageNext.isEnabled = page < pages.size - 1
        render()
    }

    private fun emptyHint(): View = TextView(requireContext()).apply {
        setText(R.string.home_empty)
        setTextColor(requireContext().getColor(R.color.text_secondary))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
    }

    /**
     * Egy csempe. Teljes szélesen: kör + felirat egymás mellett, mint az
     * eredeti három gomb. Fél szélesen: kör fölül, felirat alatta.
     */
    private fun tileView(tile: HomeTile, half: Boolean, settings: LauncherSettings, mode: PressMode): View {
        val ctx = requireContext()
        val d = resources.displayMetrics.density
        val pad = resources.getDimensionPixelSize(R.dimen.home_button_h_padding)
        val iconSize = resources.getDimensionPixelSize(R.dimen.home_icon_size)

        val root = LinearLayout(ctx).apply {
            orientation = if (half) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            clipChildren = false
            background = TileStyle.background(ctx, tile.color)
            isClickable = true
            isFocusable = true
            setPadding(pad, (8 * d).toInt(), pad, (8 * d).toInt())
            id = viewIdFor(tile)
            contentDescription = TileStyle.label(ctx, tile)
        }

        val iconBox = FrameLayout(ctx).apply { clipChildren = false }
        val icon: View = when (tile.kind) {
            TileKind.SOS -> TextView(ctx).apply {
                setText(R.string.sos_badge)
                gravity = Gravity.CENTER
                setTextColor(ctx.getColor(R.color.sos_on))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
                typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)
                background = TileStyle.circle(tile.color)
            }
            TileKind.APP -> ImageView(ctx).apply {
                setImageDrawable(AppAccess.icon(ctx, tile.packageName))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            TileKind.CALL_CONTACT -> TextView(ctx).apply {
                // Kezdobetu, mint a kedvenceknel: a nagyi a betut is felismeri.
                text = TileStyle.label(ctx, tile).trim().take(1).uppercase()
                gravity = Gravity.CENTER
                setTextColor(TileStyle.ON_ACCENT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 40f)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = TileStyle.circle(tile.color)
            }
            else -> ImageView(ctx).apply {
                TileStyle.iconRes(tile.kind)?.let(::setImageResource)
                background = TileStyle.circle(tile.color)
                val p = (20 * d).toInt()
                setPadding(p, p, p, p)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
        }
        iconBox.addView(icon, FrameLayout.LayoutParams(iconSize, iconSize))

        if (tile.kind == TileKind.PHONE || tile.kind == TileKind.MESSAGES) {
            val badge = badgeView()
            iconBox.addView(
                badge,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    resources.getDimensionPixelSize(R.dimen.badge_size),
                    Gravity.TOP or Gravity.END,
                ).apply {
                    topMargin = (-8 * d).toInt()
                    marginEnd = (-8 * d).toInt()
                },
            )
            if (tile.kind == TileKind.PHONE) missedBadge = badge else unreadBadge = badge
        }
        root.addView(iconBox, LinearLayout.LayoutParams(iconSize, iconSize))

        val label = TextView(ctx).apply {
            text = TileStyle.label(ctx, tile)
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)
            maxLines = if (half) 2 else 1
            gravity = if (half) Gravity.CENTER else Gravity.CENTER_VERTICAL or Gravity.START
        }
        val maxSp = if (half) {
            resources.getDimension(R.dimen.tile_half_label_size) / resources.displayMetrics.scaledDensity
        } else {
            resources.getDimension(R.dimen.home_label_size) / resources.displayMetrics.scaledDensity
        }
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
            label, 18, maxSp.toInt().coerceAtLeast(19), 1, TypedValue.COMPLEX_UNIT_SP,
        )
        if (half) {
            root.addView(
                label,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                    topMargin = (6 * d).toInt()
                },
            )
        } else {
            root.addView(
                label,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    marginStart = resources.getDimensionPixelSize(R.dimen.home_label_gap)
                },
            )
        }

        root.onPress(mode) { open(tile) }
        return root
    }

    private fun badgeView(): TextView = TextView(requireContext()).apply {
        setBackgroundResource(R.drawable.circle_badge)
        typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)
        gravity = Gravity.CENTER
        minWidth = resources.getDimensionPixelSize(R.dimen.badge_size)
        val p = (10 * resources.displayMetrics.density).toInt()
        setPadding(p, 0, p, 0)
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.badge_text))
        visibility = View.GONE
    }

    /**
     * A bemutató és a tesztek a régi azonosítókkal keresik a gombokat. Minden
     * fajtából csak egy van ([HomeTile.SINGLETONS]), tehát az azonosító egyedi.
     */
    private fun viewIdFor(tile: HomeTile): Int = when (tile.kind) {
        TileKind.SOS -> R.id.sos_button
        TileKind.PHONE -> R.id.phone_button
        TileKind.MESSAGES -> R.id.messages_button
        TileKind.CAMERA -> R.id.camera_button
        TileKind.GALLERY -> R.id.gallery_tile
        TileKind.FLASH -> R.id.flash_tile
        TileKind.APP, TileKind.CALL_CONTACT -> View.generateViewId()
    }

    private fun open(tile: HomeTile) {
        when (tile.kind) {
            TileKind.SOS -> host.show(Screen.SOS)
            TileKind.PHONE -> host.show(Screen.PHONE)
            TileKind.MESSAGES -> host.show(Screen.MESSAGES)
            TileKind.CAMERA -> host.show(Screen.CAMERA)
            TileKind.GALLERY -> host.show(Screen.GALLERY)
            TileKind.FLASH -> toggleTorch()
            TileKind.CALL_CONTACT -> host.startOutgoingCall(TileStyle.label(requireContext(), tile), tile.number)
            TileKind.APP -> {
                if (!AppAccess.launch(requireContext(), tile)) {
                    Toast.makeText(requireContext(), R.string.app_launch_failed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // --- fejlec ---------------------------------------------------------------

    /**
     * A kijelző lekapcsolása.
     *
     * A készülékről kiszerelték a bekapcsológombot, ezért kell a képernyőn egy
     * kijárat. A felébredés után a zárképernyő fogadja a felhasználót, mint
     * bármelyik másik elalvásnál.
     */
    private fun sleepScreen() {
        if (!host.lock.lockScreen()) {
            Toast.makeText(requireContext(), R.string.sleep_failed, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Lakat: védett mód be, admin mód ki — egy mozdulattal átadható a telefon.
     *
     * A beállítások közt is ott a védett mód kapcsoló, de az három lépés (fogaskerék
     * → görgetés → kapcsoló), és utána még ki is kell lépni az admin módból. Ez
     * a gomb pont azt a pillanatot szolgálja ki, amikor a telefon gazdát cserél.
     */
    private fun lockIntoLock() {
        viewModel.updateSettings { it.copy(lockEnabled = true) }
        if (!host.lock.engageLock()) {
            // Az orzo nelkul nincs zar. A kapcsolo ettol meg bekapcsolva
            // marad - amint az orzot bekapcsoljak, azonnal zar.
            Toast.makeText(requireContext(), R.string.settings_lock_failed, Toast.LENGTH_LONG)
                .show()
        }
        host.leaveAdminMode()
    }

    /** Ház: védett mód ki, és át a rendszer saját kezdőképernyőjére (Trebuchet). */
    private fun exitToSystemLauncher() {
        viewModel.updateSettings { it.copy(lockEnabled = false) }
        if (!host.lock.exitToSystemLauncher()) {
            Toast.makeText(
                requireContext(),
                R.string.settings_exit_launcher_failed,
                Toast.LENGTH_LONG,
            ).show()
        }
        host.leaveAdminMode()
    }

    override fun refresh() = viewModel.refresh()

    private fun render() {
        missedBadge?.setCount(viewModel.missedCount)
        unreadBadge?.setCount(viewModel.unreadCount)
    }

    /** A bemutató továbblépésekor: a kipróbált zseblámpa ne maradjon égve. */
    fun torchOff() {
        if (!torchOn) return
        toggleTorch()
    }

    private fun toggleTorch() {
        torchOn = !torchOn
        host.actions.setTorch(torchOn)
        binding.flashButton.setBackgroundResource(
            if (torchOn) R.drawable.circle_flash_on else R.drawable.circle_flash
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        missedBadge = null
        unreadBadge = null
        _binding = null
    }
}

/** Nulla jelvény nem 0-t ír ki, hanem eltűnik — különben állandó riasztás lenne. */
fun android.widget.TextView.setCount(count: Int) {
    if (count <= 0) {
        visibility = View.GONE
    } else {
        visibility = View.VISIBLE
        text = if (count > 99) "99+" else count.toString()
    }
}
