package hu.steintyqsou.grannylauncher.guard

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import hu.steintyqsou.grannylauncher.core.GuardPolicy
import hu.steintyqsou.grannylauncher.core.LockPolicy
import hu.steintyqsou.grannylauncher.data.LauncherPreferences
import hu.steintyqsou.grannylauncher.telephony.CallHub
import hu.steintyqsou.grannylauncher.ui.MainActivity

/**
 * Az őrző: rendszergazdai jog nélkül ez tartja bent a felhasználót a launcherben.
 *
 * Három réteg, mert egyik sem elég egyedül:
 *  1. **Csíkok** (`TYPE_ACCESSIBILITY_OVERLAY`): érintést elnyelő sávok az
 *     állapotsor és a navigációs sáv fölött. A sima „más appok fölött" overlay
 *     Android 8 óta a rendszersávok ALÁ kerül — az semmit nem védene.
 *  2. **Figyelés**: ha mégis előjön egy idegen Activity, vissza a launcherre;
 *     ha az értesítési sáv, visszacsukjuk.
 *  3. **Billentyűszűrés**: fizikai Áttekintés/Menü/Asszisztens gomb.
 *
 * Admin módban (PIN után) mindhárom szünetel — onnan nyílik a rendszer
 * Beállítások alkalmazása. Az ablak TARTALMÁT nem olvassuk
 * (`canRetrieveWindowContent="false"`): csak azt, melyik csomag jött elő.
 */
class GuardService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var topStrip: View? = null
    private var bottomStrip: View? = null
    private var homeBar: View? = null
    private var homeBarThin = false
    private var prefsListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null

    /** Elöl van-e egy fehérlistás idegen app — ilyenkor jön a nagy haza-sáv. */
    private var foreignApp = false

    /** A rendszer saját csomagjai + a gondozó fehérlistája. Minden eseménynél frissen. */
    private val allowed: Set<String>
        get() = LockPolicy.allowedPackages(packageName, LockStatus.userAllowed)

    private val guardListener: () -> Unit = {
        handler.post {
            syncStrips()
            if (LockStatus.active && !LockStatus.launcherVisible) goHome()
        }
    }
    private val callListener: (CallHub.Snapshot) -> Unit = { handler.post { syncStrips() } }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        // Ujrainditaskor az orzo a launcher ELOTT is elindulhat: a mentett
        // kapcsolot kovetjuk, amig a launcher at nem veszi.
        LockStatus.setLockEnabled(LauncherPreferences(this).read().lockEnabled)
        AppAccess.reload(this)
        LockStatus.addListener(guardListener)
        // A sav-beallitasok (felso csik, also sav) azonnal hassanak.
        prefsListener = LauncherPreferences(this).listen { handler.post { syncStrips() } }
        CallHub.addListener(callListener)
        // Az orzo bekapcsolas utan mindig fut: o a riasztasok telefon-figyeloinek gazdaja.
        hu.steintyqsou.grannylauncher.alert.DeviceMonitor.attach(this)
        syncStrips()
        Log.d(TAG, "az orzo elindult")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString().orEmpty()
        val cls = event.className?.toString().orEmpty()

        val activity = isActivity(pkg, cls)
        val verdict = GuardPolicy.decide(
            active = LockStatus.active,
            keyguardLocked = keyguardLocked(),
            ownPackage = packageName,
            allowed = allowed,
            packageName = pkg,
            className = cls,
            isActivity = activity,
        )
        val foreign = GuardPolicy.foreignAppInFront(
            previous = foreignApp,
            ownPackage = packageName,
            userAllowed = LockStatus.userAllowed,
            packageName = pkg,
            isActivity = activity,
        ) && verdict == GuardPolicy.Verdict.ALLOW
        if (foreign != foreignApp) {
            foreignApp = foreign
            syncStrips()
        }
        when (verdict) {
            GuardPolicy.Verdict.ALLOW -> Unit
            GuardPolicy.Verdict.GO_HOME -> {
                Log.d(TAG, "idegen ablak: $pkg/$cls - vissza a launcherre")
                goHome()
            }
            GuardPolicy.Verdict.COLLAPSE -> {
                Log.d(TAG, "rendszerpanel: $cls - visszacsukva")
                collapseSystemPanels()
            }
        }
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val code = event?.keyCode ?: return false
        return GuardPolicy.blocksKey(LockStatus.active, code)
    }

    override fun onInterrupt() = Unit

    /**
     * Az őrzőt kikapcsolták (Akadálymentesítés). A védett mód ezzel megszűnt —
     * erről a gondozónak tudnia kell.
     */
    override fun onUnbind(intent: Intent?): Boolean {
        hu.steintyqsou.grannylauncher.alert.AlertCenter.report(
            this,
            hu.steintyqsou.grannylauncher.core.alert.AlertEvent.GUARD_OFF,
        )
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        prefsListener?.let { LauncherPreferences(this).unlisten(it) }
        prefsListener = null
        LockStatus.removeListener(guardListener)
        CallHub.removeListener(callListener)
        removeStrips()
        if (instance === this) instance = null
        super.onDestroy()
    }

    /** A kijelző lekapcsolása. Android 9 alatt nincs rá akadálymentesítési út. */
    fun lockScreen(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    }

    private fun keyguardLocked(): Boolean =
        (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    /**
     * Activity-e az ablak? A párbeszédablakok, a billentyűzet, a felugró
     * értesítések nem azok, és nem is visznek ki a launcherből.
     */
    private fun isActivity(pkg: String, cls: String): Boolean {
        if (pkg.isEmpty() || cls.isEmpty()) return false
        return runCatching { packageManager.getActivityInfo(ComponentName(pkg, cls), 0) }.isSuccess
    }

    /**
     * Kifejezett Intenttel, nem `GLOBAL_ACTION_HOME`-mal: ha a kezdőképernyő
     * szerepkört valaki átállította, a HOME máshova vinne. A HOME kategória
     * miatt a launcher `onNewIntent`-je ugyanúgy dönt, mint a HOME gombnál —
     * hívás alatt nem lép haza, csak előre jön.
     */
    private fun goHome() {
        val intent = Intent(this, MainActivity::class.java)
            .setAction(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        runCatching { startActivity(intent) }
            .onFailure { Log.w(TAG, "a launcher nem hozhato elore", it) }
    }

    // A BROADCAST_CLOSE_SYSTEM_DIALOGS jog csak Android 12-tol kell; ez az ag
    // csak az alatt fut (fent az S-ag a GLOBAL_ACTION-t hasznalja).
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun collapseSystemPanels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        } else {
            // Android 11-ig barmely app bezarhatja vele a rendszerpaneleket
            // (ertesitesi sav, attekintes) - a Vissza gombbal ellentetben ez a
            // launcher sajat atfedeset (PIN, billentyuzet) nem csukja be.
            sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
        }
    }

    // --- csikok ---------------------------------------------------------------

    private fun syncStrips() {
        // A launcher latszik: nincs idegen app elol (a HOME-ra hazateres nem
        // mindig ad ablakesemenyt a sajat csomagunkrol).
        if (LockStatus.launcherVisible) foreignApp = false
        val settings = LauncherPreferences(this).read()
        val kell = GuardPolicy.strips(
            active = LockStatus.active,
            callPhase = CallHub.current.phase,
            hasNavigationBar = navigationBarHeight() > 0,
            foreignAppInFront = foreignApp,
            topStrip = settings.topStripEnabled,
            bottomBar = settings.bottomBar,
        )
        // Mas meretu sav kell: a regit levesszuk, az uj alakban kerul vissza.
        if (homeBar != null && homeBarThin != kell.homeBarThin) homeBar = syncHomeBar(homeBar, false)
        homeBarThin = kell.homeBarThin
        homeBar = syncHomeBar(homeBar, kell.homeBar, kell.homeBarThin)
        // Mindket csik fekete. A felso az ertesitesi ikonokat is eltunteti: a
        // nagyinak nincs mit kezdenie veluk, lehuzni ugysem tudja - az orat es
        // az akkut a launcher sajat allapotsora mutatja. Az also a halott
        // gombokat takarja.
        topStrip = sync(topStrip, kell.top, Gravity.TOP, statusBarHeight(), Color.BLACK)
        bottomStrip = sync(bottomStrip, kell.bottom, Gravity.BOTTOM, navigationBarHeight(), Color.BLACK)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun sync(current: View?, wanted: Boolean, gravity: Int, height: Int, color: Int): View? {
        val wm = windowManager ?: return null
        if (!wanted || height <= 0) {
            current?.let { runCatching { wm.removeView(it) } }
            return null
        }
        if (current != null) return current

        val view = View(this).apply {
            setBackgroundColor(color)
            // Minden erintest elnyel - pont ez a dolga.
            setOnTouchListener { _, _ -> true }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { this.gravity = gravity }

        return runCatching { wm.addView(view, params); view }
            .onFailure { Log.w(TAG, "a csik nem teheto ki", it) }
            .getOrNull()
    }

    private fun removeStrips() {
        topStrip = sync(topStrip, false, Gravity.TOP, 0, 0)
        bottomStrip = sync(bottomStrip, false, Gravity.BOTTOM, 0, 0)
        homeBar = syncHomeBar(homeBar, false)
    }

    /**
     * Az óriási „Vissza / Kezdőlap" sáv egy fehérlistás app alján.
     *
     * A rendszer navigációs sávja le van takarva (különben az Áttekintésből
     * bármi előjönne), ezért ez a hazaút. Két fél, egyenként a képernyő fele
     * széles és [HOME_BAR_DP] magas: remegő kézzel is eltalálható, és a
     * felirat messziről olvasható. A vissza a rendszer saját Vissza-ja
     * (`GLOBAL_ACTION_BACK`) — az appon belül lép egyet hátra.
     */
    private fun syncHomeBar(current: View?, wanted: Boolean, thin: Boolean = false): View? {
        val wm = windowManager ?: return null
        if (!wanted) {
            current?.let { runCatching { wm.removeView(it) } }
            return null
        }
        if (current != null) return current

        val density = resources.displayMetrics.density
        // Vekony: pontosan a rendszer gombsavja helyen (amit az appok amugy sem
        // hasznalnak), igy semmit nem takar ki. Gesztusnavigacional a gombsav
        // keskeny - ott a minimalis magassag miatt egy csikot takarhat.
        val height = if (thin) maxOf(navigationBarHeight(), (THIN_BAR_DP * density).toInt())
                     else (HOME_BAR_DP * density).toInt() + navigationBarHeight()
        val bar = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            setBackgroundColor(Color.BLACK)
            val pad = ((if (thin) 3 else 8) * density).toInt()
            setPadding(pad, pad, pad, pad + if (thin) 0 else navigationBarHeight())
            addView(homeBarButton("◀  " + getString(hu.steintyqsou.grannylauncher.R.string.home_bar_back), 0xFF3D4348.toInt(), thin) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            })
            addView(homeBarButton("⌂  " + getString(hu.steintyqsou.grannylauncher.R.string.home_bar_home), 0xFF2FBE5F.toInt(), thin) {
                foreignApp = false
                syncStrips()
                goHome()
            })
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.BOTTOM }

        return runCatching { wm.addView(bar, params); bar }
            .onFailure { Log.w(TAG, "a haza-sav nem teheto ki", it) }
            .getOrNull()
    }

    private fun homeBarButton(text: String, color: Int, thin: Boolean, action: () -> Unit): View {
        val density = resources.displayMetrics.density
        return android.widget.TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = if (thin) 18f else 30f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 1
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(color)
                cornerRadius = (if (thin) 12 else 24) * density
            }
            layoutParams = android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                val m = (6 * density).toInt()
                setMargins(m, 0, m, 0)
            }
            // A launcher hosszu-nyomas modja itt is el: remego kezzel a
            // veletlen erintes ne dobja ki az appbol.
            val settings = LauncherPreferences(this@GuardService).read()
            if (settings.longPressMode) {
                hu.steintyqsou.grannylauncher.ui.HoldDetector.attach(this, settings.longPressMillis) { action() }
            } else {
                setOnClickListener { action() }
            }
        }
    }

    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    /** 0, ha a készüléken nincs képernyős navigációs sáv (fizikai gombok vannak). */
    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun navigationBarHeight(): Int {
        val van = resources.getIdentifier("config_showNavigationBar", "bool", "android")
        if (van > 0 && !resources.getBoolean(van)) return 0
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    companion object {
        private const val TAG = "GuardService"

        /** A haza-sáv magassága a navigációs sáv fölött — a kezdőlap gombjaihoz mérve. */
        private const val HOME_BAR_DP = 96
        private const val THIN_BAR_DP = 44

        @Volatile
        var instance: GuardService? = null
            private set

        val isRunning: Boolean get() = instance != null

        /** A rendszer akadálymentesítési beállításai — itt kapcsolható be az őrző. */
        fun settingsIntent(): Intent =
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
