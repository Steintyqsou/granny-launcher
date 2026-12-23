package hu.steintyqsou.grannylauncher.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.commit
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.LockPolicy
import hu.steintyqsou.grannylauncher.core.AutoSpeaker
import hu.steintyqsou.grannylauncher.core.BackPolicy
import hu.steintyqsou.grannylauncher.core.CallPhase
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.OutgoingCallDelay
import hu.steintyqsou.grannylauncher.core.ProximityGuard
import hu.steintyqsou.grannylauncher.core.HomeIntentPolicy
import hu.steintyqsou.grannylauncher.data.LauncherPreferences
import hu.steintyqsou.grannylauncher.databinding.ActivityMainBinding
import hu.steintyqsou.grannylauncher.guard.LockController
import hu.steintyqsou.grannylauncher.guard.LockStatus
import hu.steintyqsou.grannylauncher.radio.RadioService
import hu.steintyqsou.grannylauncher.telephony.ActionRouter
import hu.steintyqsou.grannylauncher.telephony.CallHub
import hu.steintyqsou.grannylauncher.telephony.CallStateWatcher
import hu.steintyqsou.grannylauncher.telephony.SpeakerKeeper
import hu.steintyqsou.grannylauncher.telephony.SpeakerRequest

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    lateinit var lock: LockController
        private set
    lateinit var preferences: LauncherPreferences
        private set
    lateinit var actions: ActionRouter
        private set

    private val viewModel: LauncherViewModel by viewModels()

    /** Admin mód: a fogaskerék és a beállítások csak ezután látszanak. */
    var adminMode: Boolean = false
        private set(value) {
            field = value
            // Admin modban az orzo szunetel: innen nyilnak a rendszer
            // Beallitasai, amiket kulonben azonnal kidobna.
            LockStatus.setAdminMode(value)
        }

    /** PIN után ide megyünk (pl. a híd figyelmeztetéséről); `null`: marad a mostani képernyő. */
    private var pinTarget: Screen? = null

    private val handler = Handler(Looper.getMainLooper())
    private var volumeUpDown = false
    private var volumeDownDown = false
    private val openPin = Runnable { showPin() }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            // Megtagadas eseten sincs teendo: a repository ures listat ad, a
            // launcher pedig mukodik tovabb. A hianyt a kepernyo maga mondja el.
            (currentFragment() as? Refreshable)?.refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Ha a piros Vissza a kezdolapra visz, a beagyazott kepernyok cime elott
        // egy kis nyil lep egyet vissza.
        supportFragmentManager.registerFragmentLifecycleCallbacks(
            object : androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentViewCreated(
                    fm: androidx.fragment.app.FragmentManager,
                    f: Fragment,
                    v: android.view.View,
                    savedInstanceState: Bundle?,
                ) {
                    if (f.id == R.id.fragment_container) bindTitleBack(v)
                }
            },
            false,
        )

        lock = LockController(this)
        preferences = LauncherPreferences(this)
        actions = ActionRouter(this)
        // A kihangositas gondozoja a FOLYAMAT szintjen fut, nem itt: a radios
        // gombbal inditott hivasnal nem biztos, hogy van elotérben kepernyo.
        SpeakerKeeper.attach(this)

        // Visszaallitott allapotnal a rendszer mar visszatette a kepernyot: a
        // megjegyzett nevet ahhoz igazitjuk, kulonben a ketto elterne.
        if (savedInstanceState != null) {
            currentFragment()?.tag?.let { tag ->
                Screen.values().firstOrNull { it.name == tag }?.let { currentScreen = it }
            }
        }
        if (savedInstanceState == null) {
            show(if (opensMessages(intent)) Screen.MESSAGES else Screen.HOME)
            // Az elso inditaskor a bevezeto keri az engedelyeket, lepesenkent.
            if (preferences.onboardingDone) requestMissingPermissions()
        }

        // A kepernyo-figyelot az Activity TELJES eletere kotjuk. Korabban az
        // onStart/onStop parban volt - a kepernyo lekapcsolasakor viszont az
        // Activity is megall, es a visszakapcsolast mar nem lattuk: a
        // zarkepernyo soha nem jott elo.
        registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            },
        )

        // A vedelem a beallitasbol el: a kapcsolo atbillentese azonnal hasson,
        // ne csak a kovetkezo inditaskor.
        viewModel.settings.observe(this) { settings ->
            touchGuardEnabled = settings.touchGuardEnabled
            syncProximity()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // A bemutato alatt a Vissza nem csinal semmit: veletlenul se
                // zokkentse ki. Leallitani a buborek "Bemutato vege" gombjaval lehet.
                if (tour != null) return
                // Launcherbol a vissza-gomb nem lephet ki: az uresen hagyna a
                // kepernyot, es a nagyi nem tudna visszajonni. A dontes maga a
                // BackPolicy-ban van, hogy eszkoz nelkul is merheto legyen -
                // kulonosen az, hogy HIVAS KOZBEN a gomb halott.
                val decision = BackPolicy.decide(
                    phase = CallHub.current.phase,
                    lockShowing = supportFragmentManager.findFragmentByTag(LOCK_TAG) != null,
                    hasOverlay = overlayFragment() != null,
                    onHome = currentFragment() is HomeFragment,
                )
                when (decision) {
                    BackPolicy.Action.NOTHING -> Unit
                    BackPolicy.Action.DISMISS_OVERLAY -> dismissOverlay()
                    // A rendszer Vissza gombja (haromszog) MINDIG csak egy szintet lep;
                    // a nagy piros Vissza sav az, ami alapbol a kezdolapra visz.
                    BackPolicy.Action.GO_HOME -> show(currentScreen.backTarget())
                }
            }
        })
    }

    override fun onStart() {
        super.onStart()
        started = true
        LockStatus.launcherVisible = true
        syncProximity()
        // A megnyitas MINDIG zar: a védett mód nem elfelejtheto beallitas.
        if (LockPolicy.shouldLockOnStart(lock.state)) {
            lock.engageLock()
            // A mentett allapot kovesse a valosagot - kulonben a beallitasok
            // kapcsoloja kikapcsolt zarat mutatna egy zart telefonon.
            if (preferences.read().lockEnabled.not()) {
                viewModel.updateSettings { it.copy(lockEnabled = true) }
            }
        }
        // Az elalvaskor elmaradt kezdolap-allitas potlasa. A hivasfigyelo
        // bekotese ELOTT: az azonnal lefut, es ha kozben hivas erkezett, az o
        // kepernyoje az erosebb.
        applyPendingHome()
        // A radio-figyeles a betanitott gombokkal jar: ha van legalabb egy,
        // indulaskor is menjen. Enelkul ujrainditas utan a segelyhivo gomb
        // NEMAN nem mukodne - a beallitasban ott allna, hogy be van allitva.
        RadioService.sync(this)
        // A jelzoket MEG a figyelo elott beallitjuk: ha a hivas mar fut, amikor
        // az Activity elindul (alvo kepernyorol ebredve pont ez tortenik), a
        // kepernyonek azonnal ebren kell maradnia.
        applyCallWindowFlags(CallHub.current.phase)
        CallHub.addListener(callListener)
        callWatcher.start()
        if (locked) showLock()
        // A kotelezo bemutato ujrainditas utan is folytatodik.
        handler.post { resumeTourIfPending() }
    }

    override fun onStop() {
        started = false
        LockStatus.launcherVisible = false
        syncProximity()
        callWatcher.stop()
        CallHub.removeListener(callListener)
        super.onStop()
    }

    /**
     * A hívás állapota vezérli a képernyőt. A figyelő nélkül a bejövő hívás
     * képernyő megvolt, de soha nem jött elő — a telefon csengett, és a nagyi
     * csak a kezdőlapot látta.
     */
    private val callListener: (CallHub.Snapshot) -> Unit = { snapshot ->
        runOnUiThread {
            applyCallWindowFlags(snapshot.phase)
            // A visszahivas csak akkor rendezi a nem fogadott hivast, ha a
            // vonal letrejott - ezt itt latjuk, egy helyen.
            viewModel.onCallPhase(snapshot.phase)
            if (snapshot.phase != CallPhase.IDLE) dismissLockForCall()

            val target = when (snapshot.phase) {
                CallPhase.RINGING -> Screen.INCOMING
                // Kicsengés közben is a hívás képernyő látszik — ott a vonalidő
                // helyett az áll, hogy még kicseng.
                CallPhase.DIALING, CallPhase.ACTIVE -> Screen.IN_CALL
                CallPhase.IDLE -> null
            }
            when {
                target != null && currentScreen != target -> show(target)
                target == null && currentScreen in CALL_SCREENS -> show(Screen.HOME)
            }
            // Hivas alatt a bemutato felreall (a hivas a fontosabb), utana folytatodik.
            tour?.let { overlay ->
                if (snapshot.phase != CallPhase.IDLE) {
                    overlay.visibility = android.view.View.GONE
                } else if (overlay.visibility != android.view.View.VISIBLE) {
                    overlay.visibility = android.view.View.VISIBLE
                    tourStep?.let(::showTourStep)
                }
            }
            // A nem fogadott hivas csak a hivas VEGEN kerul a naploba, ezert a
            // jelvenyt akkor kell ujraszamolni - nem a csenges pillanataban.
            if (snapshot.phase == CallPhase.IDLE) viewModel.refresh()
        }
    }

    /**
     * Véletlen érintés elleni védelem.
     *
     * A közelségérzékelő letakarva (zseb, táska, fülhöz emelt telefon) minden
     * érintés véletlen: hívás indulhat, üzenet mehet el, az arc szétvághatja a
     * beszélgetést. A döntés a [ProximityGuard]-ban van, hogy mérhető legyen.
     */
    private val sensors: SensorManager? by lazy {
        getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    private val proximitySensor: Sensor? by lazy {
        sensors?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    }

    /** Igaz, ha a készüléken egyáltalán van mit letakarni. */
    val hasProximitySensor: Boolean get() = proximitySensor != null

    private var touchGuardEnabled = false
    private val proximityWatcher = ProximityGuard.Watcher()
    private var proximityRegistered = false
    private var proximityLogged = false
    private var started = false

    private val proximityListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val range = proximitySensor?.maximumRange ?: 0f
            val value = event.values.firstOrNull() ?: return
            // A naplosor a merohely: erzekelonkent mas a skala, es a hibas
            // `maximumRange` NEMAN kikapcsolja a vedelmet. Az ELSO merest is
            // kiirjuk - abbol latszik a skala -, utana csak a valtozasokat.
            val changed = proximityWatcher.onReading(value, range)
            if (changed || !proximityLogged) {
                proximityLogged = true
                Log.d(TAG, "kozelseg: ertek=$value max=$range takarva=${proximityWatcher.covered}")
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /**
     * Itt hal el az érintés, ha a védelem be van kapcsolva és takarva van.
     *
     * A `dispatchTouchEvent` a legfelső pont: minden gomb, minden fragment és
     * minden átfedés alatta van, tehát egyetlen koppintás sem kerülheti meg. A
     * hardveres gombok viszont működnek — a hangerő-párossal így akkor is be
     * lehet jutni az admin módba, ha az érzékelő beragadna.
     */
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (ProximityGuard.blocksTouch(touchGuardEnabled, proximityWatcher.covered)) return true
        return super.dispatchTouchEvent(ev)
    }

    private fun syncProximity() {
        val kell = touchGuardEnabled && started && proximitySensor != null
        if (kell == proximityRegistered) return
        Log.d(TAG, "veletlen erintes elleni vedelem: $kell (kapcsolo=$touchGuardEnabled)")
        val manager = sensors ?: return
        val sensor = proximitySensor ?: return
        if (kell) {
            manager.registerListener(proximityListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        } else {
            manager.unregisterListener(proximityListener)
            // A takaras allapotat is elengedjuk. Enelkul a legutolso
            // "letakarva" ertek bennragadna, es a vedelem visszakapcsolasa
            // utan a kepernyo azonnal halott lenne - erzekelo nelkul is.
            proximityWatcher.release()
        }
        proximityRegistered = kell
    }

    private var currentScreen: Screen = Screen.HOME

    /** Az épp látható képernyő (az app-lista ebből tudja, melyik szerepben nyílt). */
    val activeScreen: Screen get() = currentScreen

    /** A kezdőlap-szerkesztőben kiválasztott csempe (lásd [TileEditFragment]). */
    var editingTileId: String? = null

    /** Igaz, amíg a képernyő elalvása óta nem oldották fel a sarkokkal. */
    private var locked = false

    /**
     * Igaz, ha a kezdőlapra állás még hátravan.
     *
     * Az elalvás pillanatában az Activity már meg is állhatott, olyankor pedig
     * a fragment-csere kivételt dobna (mentett állapot). Ezért jelző: az
     * `onStart` felébredéskor újrapróbálja — enélkül némán elmaradna, és a
     * gondozó a beállítások közepén adná át a telefont.
     */
    private var pendingHome = false

    /**
     * A kezdőlapra állás elalvás után.
     *
     * Az admin mód is véget ér: a fogaskerék ne maradjon kint azon a
     * telefonon, amit épp átadnak.
     */
    private fun applyPendingHome() {
        if (!pendingHome) return
        if (supportFragmentManager.isStateSaved) return
        pendingHome = false
        adminMode = false
        // A zarat nem szedjuk le - eppen az a dolga, hogy ott legyen. Minden
        // mast (PIN, billentyuzet) igen: az sem valo az atadott telefonra.
        if (supportFragmentManager.findFragmentByTag(LOCK_TAG) == null) dismissOverlay()
        show(Screen.HOME)
    }

    /**
     * A képernyő elalvása és felébredése. A telefon magától is elalszik (a
     * képernyőt ébren tartó jelzők csak hívás alatt élnek), és a bekapcsológomb
     * is lekapcsolhatja — onnantól kell a zár.
     */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    // Bemutato alatt (ha megis lekapcsoljak) nincs zar es nincs
                    // hazaugras: visszakapcsolva ugyanott folytatodik.
                    if (tour != null) return
                    locked = true
                    // A mar kint levo zar sorrendje alljon vissza az elejere:
                    // a felbehagyott zar kulonben egy lepessel kozelebb ebredne
                    // a nyitashoz, mint ahogy elaludt.
                    (supportFragmentManager.findFragmentByTag(LOCK_TAG) as? LockFragment)
                        ?.resetSequence()
                    // Elalvas utan a telefon MINDIG a kezdolapon ebred: a
                    // gondozo feloldja a zarat, es rogton atadhatja. Ami
                    // kepernyo nyitva maradt, az nem oda valo.
                    pendingHome = HomeIntentPolicy.shouldGoHomeAfterSleep(CallHub.current.phase)
                    applyPendingHome()
                }
                Intent.ACTION_SCREEN_ON -> {
                    if (tour != null) tourStep?.let(::showTourStep)
                    else if (locked) showLock()
                }
            }
        }
    }

    /** Hogyan kell megnyomni a gombokat — az egész alkalmazásra egységesen. */
    val pressMode: PressMode
        get() = PressMode.of(preferences.read())

    /**
     * Kérés arra, hogy a hívás kihangosítva szóljon.
     *
     * A tényleges kapcsolást a [SpeakerKeeper] végzi, a folyamat szintjén — a
     * rádiós gombbal indított hívásnál nem biztos, hogy van előtérben képernyő.
     */
    fun requestSpeakerWhenActive() {
        SpeakerRequest.request()
    }

    /**
     * A képernyőt ébren tartó jelzők CSAK hívás alatt élnek.
     *
     * Állandóan bekapcsolva a telefon soha nem aludna el: a launcher a
     * kezdőképernyő, tehát mindig látszik, és a `TURN_SCREEN_ON` újra meg újra
     * felkapcsolná a kijelzőt. Így viszont csengéskor magától felébred — a nagyi
     * ne csak a rezgésből tudja, hogy hívják.
     */
    private fun applyCallWindowFlags(phase: CallPhase) {
        val duringCall = phase != CallPhase.IDLE
        // A bemutato alatt sem alszik el: kozben lealudva osszezavarodott.
        if (duringCall || tour != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        applyNavigationBar(phase)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(duringCall)
            setTurnScreenOn(duringCall)
        } else {
            @Suppress("DEPRECATION")
            val flags = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            if (duringCall) window.addFlags(flags) else window.clearFlags(flags)
        }
    }

    /**
     * Hívás alatt a rendszer navigációs sávja eltűnik.
     *
     * A sáv a hívás képernyője alatt is ott maradt, és a kis vissza-nyíl
     * kidobta a hívást: a fogadás gomb helyett a kezdőlap jött, a hívás meg
     * csengett tovább. A gomb magát a döntést is elnyeli ([BackPolicy]) — ez
     * itt a másik fele: amit nem látni, azt véletlenül sem nyomják meg.
     *
     * `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`: ha valaki mégis felhúzza a
     * sávot, magától visszabújik. Kilépni így sem lehet, mert a gomb halott.
     */
    private fun applyNavigationBar(phase: CallPhase) {
        val controller = WindowInsetsControllerCompat(window, binding.root)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (BackPolicy.hideNavigationBar(phase)) {
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    private val callWatcher by lazy { CallStateWatcher(this) }

    /** A HOME gomb ide érkezik vissza; ilyenkor a kezdőlapra kell állni. */
    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)

        // Kepernyokepekhez (csak debug buildben): peldaadatok a bemutato nelkul,
        // hogy a telefon valodi nevjegyei es uzenetei ne keruljenek a kepekre.
        // adb shell am start -n hu.steintyqsou.grannylauncher/.ui.MainActivity --ez screenshot_demo true
        if (intent?.hasExtra(EXTRA_SCREENSHOT_DEMO) == true &&
            (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        ) {
            viewModel.demoMode = intent.getBooleanExtra(EXTRA_SCREENSHOT_DEMO, false)
            intent.getStringExtra(EXTRA_SCREENSHOT_LANG)?.let { code ->
                preferences.language = code
                androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                    androidx.core.os.LocaleListCompat.forLanguageTags(code)
                )
            }
            return
        }

        val phase = CallHub.current.phase
        applyCallWindowFlags(phase)

        // Uj uzenet ertesitese, vagy mas app uzenetirast ker: az Uzenetek.
        // Hivas alatt nem: azt a kepernyot a hivasfigyelo birtokolja.
        if (opensMessages(intent) && phase == CallPhase.IDLE) {
            if (supportFragmentManager.findFragmentByTag(LOCK_TAG) == null) dismissOverlay()
            show(Screen.MESSAGES)
            return
        }

        // EZ VOLT A HIBA: csengeskor MI MAGUNK inditjuk ujra az Activityt
        // (LauncherInCallService.wakeUpForCall), hogy a kepernyo felebredjen -
        // es a sajat ebresztesunk itt hazalepett. A bejovo hivas kepernyoje
        // felvillant, majd a kezdolap valtotta fel, a `currentScreen` pedig
        // INCOMING maradt, ezert a hivasfigyelo mar nem is hozta vissza: a
        // hivast VEGIG nem lehetett felvenni. A dontes a HomeIntentPolicy-ban
        // volt megirva es letesztelve - csak eppen soha nem hivtuk meg.
        //
        // Hivas alatt a kepernyot KIZAROLAG a callListener valasztja.
        // A bemutato alatt a Kezdolap gomb nem zokkenti ki: a lepes marad.
        // (Hivas eseten a hivasfigyelo ennek ellenere atveszi a kepernyot.)
        if (tour != null && phase == CallPhase.IDLE) return

        val fromHomeButton = intent?.hasCategory(Intent.CATEGORY_HOME) == true
        if (!HomeIntentPolicy.shouldGoHome(fromHomeButton, phase)) return

        // A zarkepernyot a HOME gomb nem nyithatja ki - ugyanaz a szabaly, mint
        // a vissza-gombnal: az a kijarat nem nyilhat egy gombnyomasra.
        if (supportFragmentManager.findFragmentByTag(LOCK_TAG) == null) dismissOverlay()

        // A `currentScreen`-t akkor is szinkronban tartjuk, ha nem cserelunk
        // fragmentet: elcsuszva a hivasfigyelo osszehasonlitasa hazudna, es a
        // hivaskepernyo nem jonne elo.
        if (currentFragment() is HomeFragment) currentScreen = Screen.HOME else show(Screen.HOME)
    }

    /**
     * Hangerő fel + le együtt, 3 másodpercig: rejtett admin-belépő. Azért a
     * hardveres gombokon van, mert védett módban a képernyőn nincs kijárat.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> volumeUpDown = true
            KeyEvent.KEYCODE_VOLUME_DOWN -> volumeDownDown = true
            else -> return super.onKeyDown(keyCode, event)
        }
        if (volumeUpDown && volumeDownDown) {
            handler.removeCallbacks(openPin)
            handler.postDelayed(openPin, ADMIN_HOLD_MS)
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> volumeUpDown = false
            KeyEvent.KEYCODE_VOLUME_DOWN -> volumeDownDown = false
            else -> return super.onKeyUp(keyCode, event)
        }
        handler.removeCallbacks(openPin)
        return true
    }

    fun show(requested: Screen) {
        // Amig a bevezeto nincs kesz, a kezdolap helyett az jon: a telefon
        // felkesz allapotban ne keruljon a nagyihoz.
        // A kezdolap szerkesztoje csak PIN utan: ha az admin mod kozben veget
        // ert (elalvas), a kezdolapra visz, nem a szerkesztobe.
        val allowed = if (requested in EDIT_SCREENS && !adminMode) Screen.HOME else requested
        val screen =
            if (allowed == Screen.HOME && !preferences.onboardingDone) Screen.ONBOARDING else allowed
        currentScreen = screen
        val fragment: Fragment = when (screen) {
            Screen.HOME -> HomeFragment()
            Screen.SOS -> SosFragment()
            Screen.SETTINGS, Screen.SETTINGS_CALL, Screen.SETTINGS_HANDLING, Screen.SETTINGS_RADIO ->
                SettingsFragment.newInstance(screen)
            Screen.SETTINGS_ALERTS, Screen.SETTINGS_CAREGIVERS, Screen.SETTINGS_CAREGIVER,
            Screen.SETTINGS_ALERT_EVENTS, Screen.SETTINGS_ALERT_GROUP, Screen.SETTINGS_TELEGRAM,
            Screen.SETTINGS_TELEGRAM_CHATS, Screen.SETTINGS_MQTT, Screen.SETTINGS_ALERT_FORMAT ->
                AlertSettingsFragment.newInstance(screen)
            Screen.SETTINGS_BRIDGE -> BridgeSettingsFragment()
            Screen.BRIDGE_WEB -> BridgeWebFragment()
            Screen.PHONE -> PhoneFragment()
            Screen.MESSAGES -> MessagesFragment()
            Screen.AUTO_ANSWER -> AutoAnswerFragment()
            Screen.INCOMING -> IncomingCallFragment()
            Screen.IN_CALL -> InCallFragment()
            Screen.REMOTE -> RemoteFragment()
            Screen.CONTACT_EDITOR -> ContactEditorFragment.newInstance(null)
            Screen.CAMERA -> CameraFragment()
            Screen.GALLERY -> GalleryFragment()
            Screen.ONBOARDING -> OnboardingFragment()
            Screen.HOME_EDIT -> HomeEditFragment()
            Screen.TILE_EDIT -> TileEditFragment()
            Screen.APPS_PICK, Screen.APPS_ALLOWED -> AppsFragment()
        }
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragment_container, fragment, screen.name)
        }
    }

    private fun opensMessages(intent: Intent?): Boolean =
        intent?.action == ACTION_OPEN_MESSAGES ||
            intent?.action == Intent.ACTION_SENDTO ||
            (intent?.action == Intent.ACTION_SEND && intent.data?.scheme?.startsWith("sms") == true)

    /**
     * A képválasztó (átfedés). A kiválasztott kép a `requestKey`-en jön vissza
     * ([ImagePickerFragment.RESULT_URI]).
     */
    fun showImagePicker(requestKey: String) {
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.overlay_container, ImagePickerFragment.newInstance(requestKey), IMAGE_PICKER_TAG)
        }
    }

    /**
     * A névjegykezelő, admin módban. `null`: új névjegy.
     *
     * Rendes képernyő, nem átfedés: a név és a szám beírása a saját
     * billentyűzettel átfedésként jön elő, és az leváltaná a kezelőt.
     */
    fun showContactEditor(contact: hu.steintyqsou.grannylauncher.core.Contact?) {
        if (supportFragmentManager.isStateSaved) return
        currentScreen = Screen.CONTACT_EDITOR
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.fragment_container,
                ContactEditorFragment.newInstance(contact),
                Screen.CONTACT_EDITOR.name,
            )
        }
    }

    /** Több engedély egy párbeszédben (pl. kamera + mikrofon). */
    fun requestPermissions(permissions: List<String>) {
        val missing = permissions.filter {
            checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }

    /** Engedélykérés menet közben — a névjegy írását a régi telepítés még nem kérte. */
    fun requestPermission(permission: String) {
        if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(arrayOf(permission))
        }
    }

    /**
     * A zárképernyő megjelenítése. A képernyő elalvása "élesíti", és a
     * felébredés hozza elő — kivéve, ha közben hívás van.
     */
    fun showLock() {
        if (!preferences.read().lockScreenEnabled) return
        if (tour != null) return
        // A bevezeto alatt a gondozo allitja be a telefont: nincs mit lezarni.
        if (!preferences.onboardingDone) return
        if (CallHub.current.phase != CallPhase.IDLE) return
        if (supportFragmentManager.findFragmentByTag(LOCK_TAG) != null) return
        // Mentett allapot mellett a commit kivetelt dob; ilyenkor az onStart
        // ugyis ujraprobalja, mert a `locked` igaz marad.
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.overlay_container, LockFragment(), LOCK_TAG)
        }
    }

    fun onUnlocked() {
        locked = false
        dismissOverlay()
    }

    fun showPin() {
        if (overlayFragment() != null) return
        pinTarget = null
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.overlay_container, PinFragment(), PIN_TAG)
        }
    }

    /**
     * Csengéskor a zárképernyő félreáll.
     *
     * A nagyinak ilyenkor nem kirakóst kell megoldania, hanem fel kell vennie a
     * telefont — és a hívás úgyis a hívásképernyőt hozza elő.
     */
    private fun dismissLockForCall() {
        locked = false
        supportFragmentManager.findFragmentByTag(LOCK_TAG)?.let { fragment ->
            supportFragmentManager.commit { setReorderingAllowed(true); remove(fragment) }
        }
    }

    /**
     * Szövegbevitel a saját billentyűzettel.
     *
     * Minden szövegbevitel ezen megy át — nincs több rendszer-párbeszédablak,
     * mert védett módban a rendszer billentyűzete nem jön elő fölé. Az eredmény
     * a `requestKey`-en érkezik vissza (`setFragmentResultListener`), tehát a
     * hívó képernyő akkor is megkapja, ha közben újraépült.
     */
    fun showTextInput(
        requestKey: String,
        title: String,
        initial: String,
        layout: Keyboard.Layout,
        maxLength: Int,
        systemKeyboard: Boolean = false,
    ) {
        if (supportFragmentManager.isStateSaved) return
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.overlay_container,
                TextInputFragment.newInstance(requestKey, title, initial, layout, maxLength, systemKeyboard),
                TEXT_INPUT_TAG,
            )
        }
    }

    /**
     * Hívás indítása a KÉPERNYŐRŐL.
     *
     * Ha a késleltetés be van kapcsolva, előbb visszaszámlálás jön, ami
     * lefújható — a nagy gombokat véletlenül is el lehet találni. A rádiós
     * gomb, az SOS és az automatikus fogadás nem ezen az úton megy: ott a
     * késleltetés ártana.
     */
    fun startOutgoingCall(name: String, number: String) {
        if (number.isBlank()) return
        val settings = preferences.read()
        val seconds = OutgoingCallDelay.secondsFor(
            enabled = settings.outgoingDelayEnabled,
            seconds = settings.outgoingDelaySeconds,
        )
        if (seconds <= 0 || supportFragmentManager.isStateSaved) {
            placeCallNow(number)
            return
        }
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.overlay_container,
                CallCountdownFragment.newInstance(name, number, seconds),
                COUNTDOWN_TAG,
            )
        }
    }

    /**
     * A tényleges tárcsázás.
     *
     * A visszahívás megjegyzése ITT van, nem a hívás gombjánál: a lefújt
     * visszaszámlálás után egy fuggoben maradt jelolés a KOVETKEZO hívásnál
     * tuntetne el egy nem fogadott hivast, amit senki nem hivott vissza.
     */
    fun placeCallNow(number: String) {
        viewModel.noteCallback(number)
        // Az automatikus kihangositas MINDEN hivasra vonatkozik, a kimenore is.
        if (preferences.read().autoSpeaker) requestSpeakerWhenActive()
        if (actions.placeCall(number) == hu.steintyqsou.grannylauncher.telephony.ActionRouter.Outcome.FAILED) {
            android.widget.Toast.makeText(this, R.string.action_failed, android.widget.Toast.LENGTH_LONG)
                .show()
        }
    }

    fun dismissOverlay() {
        overlayFragment()?.let { fragment ->
            supportFragmentManager.commit { setReorderingAllowed(true); remove(fragment) }
        }
    }

    /**
     * Egy MEGHATÁROZOTT átfedés levétele. Nem „ami épp fent van": láncolt
     * bevitelnél (szám → név) addigra már a következő képernyő lehet sorban.
     */
    fun dismissOverlay(fragment: Fragment) {
        if (!fragment.isAdded || supportFragmentManager.isStateSaved) return
        supportFragmentManager.commit { setReorderingAllowed(true); remove(fragment) }
    }

    /**
     * A PIN után CSAK az admin mód kapcsol be — a beállítások a fogaskerékkel
     * nyílnak. A képernyő, ahonnan a PIN jött, újraépül, hogy az admin elemei
     * (fogaskerék, lakat, ház, ceruzák) megjelenjenek rajta. Hívás alatt nem
     * nyúlunk hozzá: azt a képernyőt a hívásfigyelő birtokolja.
     */
    fun onPinAccepted() {
        adminMode = true
        hu.steintyqsou.grannylauncher.alert.AlertCenter.report(this, hu.steintyqsou.grannylauncher.core.alert.AlertEvent.ADMIN_ENTERED)
        dismissOverlay()
        val target = pinTarget
        pinTarget = null
        if (currentScreen !in CALL_SCREENS) show(target ?: currentScreen)
    }

    /**
     * Egy védett képernyő: admin módban azonnal, különben előbb PIN. Ha a PIN
     * elmarad, nem próbálkozunk újra — a következő koppintás kérdez újra.
     */
    fun openWithPin(target: Screen) {
        if (adminMode) return show(target)
        showPin()
        pinTarget = target
    }

    /**
     * A nagy piros Vissza sáv: alapból mindig a kezdőlapra,
     * beállítva egy lépést vissza ([oneStep]).
     */
    fun goBack(oneStep: Screen) {
        show(if (preferences.read().backAlwaysHome) Screen.HOME else oneStep)
    }

    /** A cím előtti kis ‹: egy lépés vissza — csak ha a Vissza sáv a kezdőlapra visz, és van hova lépni. */
    private fun bindTitleBack(root: android.view.View) {
        val title = root.findViewById<android.widget.TextView>(R.id.screen_title) ?: return
        val target = currentScreen.backTarget()
        if (!preferences.read().backAlwaysHome || target == Screen.HOME) return
        title.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_title_back, 0, 0, 0)
        title.contentDescription = getString(R.string.title_back_one_step)
        title.onPress(pressMode) { show(target) }
    }

    /**
     * Beállító mód a bevezető alatt: az őrző szünetel (mint admin módban), hogy
     * a rendszer beállításai megnyílhassanak.
     */
    fun setSetupMode(on: Boolean) {
        if (adminMode != on) adminMode = on
    }

    /** A bevezető vége: a zár bekapcsol, és a kezdőlap jön. */
    fun finishOnboarding() {
        preferences.onboardingDone = true
        adminMode = false
        lock.engageLock()
        show(Screen.HOME)
    }

    // --- elo bemutato -----------------------------------------------------------

    private var tour: TourOverlay? = null
    private var tourStep: hu.steintyqsou.grannylauncher.core.Tour.Step? = null

    /**
     * Élő bemutató a valódi képernyőkön. A bevezető után magától indul, és a
     * jobb felső X-szel bármikor bezárható ([closeTour]) — a Vissza és a
     * Kezdőlap gomb viszont nem zökkenti ki. Ha közben újraindul a telefon,
     * ugyanott folytatódik ([resumeTourIfPending]). A végén a fogaskerékre
     * koppintva megnyílnak a Beállítások — ott ér véget.
     *
     * A Beállításokból újraindítható.
     */
    fun startTour(from: hu.steintyqsou.grannylauncher.core.Tour.Step = hu.steintyqsou.grannylauncher.core.Tour.STEPS.first()) {
        if (tour != null) return
        preferences.tourDone = false
        val overlay = TourOverlay(
            this,
            onPrimary = ::tourPrimary,
            onSecondary = ::tourSecondary,
            onHoleTap = ::tourHoleTapped,
            onClose = ::closeTour,
        )
        // Peldaadatok a listakban, es a kijelzo nem alszik el a bemutato alatt.
        viewModel.demoMode = true
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        (binding.root as android.view.ViewGroup).addView(
            overlay,
            android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        tour = overlay
        showTourStep(from)
    }

    /** Indításkor: ha a bevezető kész, de a bemutató még nem, ott folytatja, ahol abbamaradt. */
    private fun resumeTourIfPending() {
        if (tour != null || !preferences.onboardingDone || preferences.tourDone) return
        if (CallHub.current.phase != CallPhase.IDLE) return
        val saved = hu.steintyqsou.grannylauncher.core.Tour.STEPS
            .firstOrNull { it.name == preferences.tourStep }
            ?: hu.steintyqsou.grannylauncher.core.Tour.STEPS.first()
        startTour(saved)
    }

    private fun showTourStep(step: hu.steintyqsou.grannylauncher.core.Tour.Step) {
        val overlay = tour ?: return
        // A zseblampas lepesrol tovabblepve a lampa kialszik.
        if (tourStep?.target == hu.steintyqsou.grannylauncher.core.Tour.Target.FLASH && step != tourStep) {
            (currentFragment() as? HomeFragment)?.torchOff()
            actions.setTorch(false)
        }
        tourStep = step
        preferences.tourStep = step.name
        if (step.needsTrial) {
            val s = preferences.read()
            val layout = preferences.homeLayout
            if (!s.flashEnabled || !hu.steintyqsou.grannylauncher.core.HomeLayouts.hasCamera(layout)) {
                viewModel.updateSettings { it.copy(flashEnabled = true) }
                // A Kamera csempe az SOS melle kerul - a bemutato vegen dontenek rola.
                preferences.homeLayout = hu.steintyqsou.grannylauncher.core.HomeLayouts.withCamera(layout)
                (currentFragment() as? HomeFragment)?.reloadLayout()
                // Megjegyezzuk, hogy a bemutato kapcsolta be: az X ezt visszacsinalja.
                preferences.tourEnabledTrial = true
            }
        }
        val screen = Screen.valueOf(step.screen)
        if (step.needsAdmin && !adminMode) {
            // A fogaskerek csak gondozoi modban latszik: a bemutato oda valt,
            // es a kezdolap ujraepul, hogy elojojjon.
            adminMode = true
            tourEnabledAdmin = true
            show(screen)
        } else if (currentScreen != screen || currentFragment()?.tag != screen.name) {
            // A tenylegesen lathato kepernyot nezzuk: ujrainditas utan a rendszer
            // visszaallithat egy masikat, mint amit a launcher megjegyzett.
            show(screen)
        }
        // A kepernyo csereje es elrendezese utan keressuk meg a gombot.
        handler.postDelayed({
            if (tour !== overlay || tourStep != step) return@postDelayed
            val link = hu.steintyqsou.grannylauncher.core.Links.SPEED_DIAL_INFO
            val keepQuestion = step == hu.steintyqsou.grannylauncher.core.Tour.Step.KEEP_TRIAL
            overlay.show(
                target = tourTargetRect(step.target, overlay),
                message = getString(TourTexts.message(step)),
                centered = if (step.showsLink) "${getString(R.string.tour_more_info)}\n$link" else null,
                // Nincs "Bemutato vege" gomb: vegig kell menni rajta. Az utolso
                // lepesen gomb sincs - a fogaskereket kell megnyomni.
                primaryLabel = when {
                    keepQuestion -> getString(R.string.tour_keep)
                    step.advanceOnTap && hu.steintyqsou.grannylauncher.core.Tour.isLast(step) -> null
                    else -> getString(R.string.onboarding_next)
                },
                secondaryLabel = if (keepQuestion) getString(R.string.tour_turn_off) else null,
                tryIt = step.tryIt,
                image = if (step.showsLink) QrCode.of(link, TOUR_QR_PX) else null,
            )
        }, TOUR_LAYOUT_DELAY_MS)
    }

    /** A kiemelendő gomb helye a bemutató rétegében; `null`, ha nincs (vagy nem látszik). */
    private fun tourTargetRect(target: hu.steintyqsou.grannylauncher.core.Tour.Target, overlay: android.view.View): android.graphics.RectF? {
        val id = TourTexts.viewId(target) ?: return null
        val view = currentFragment()?.view?.findViewById<android.view.View>(id) ?: return null
        if (!view.isShown || view.width == 0) return null
        val v = IntArray(2).also(view::getLocationInWindow)
        val o = IntArray(2).also(overlay::getLocationInWindow)
        val left = (v[0] - o[0]).toFloat()
        val top = (v[1] - o[1]).toFloat()
        return android.graphics.RectF(left, top, left + view.width, top + view.height)
    }

    /**
     * Koppintás a kipróbálható gombra. Ahol a gomb máshová visz (kamera,
     * exponáló, fogaskerék), a bemutató magától továbblép — kicsit később,
     * hogy a gomb előbb végrehajtsa a dolgát.
     */
    private fun tourHoleTapped() {
        val step = tourStep ?: return
        if (!step.advanceOnTap) return
        handler.postDelayed({ if (tourStep == step) tourPrimary() }, TOUR_TAP_ADVANCE_MS)
    }

    private fun tourPrimary() {
        val step = tourStep ?: return
        val next = hu.steintyqsou.grannylauncher.core.Tour.next(step)
        if (step == hu.steintyqsou.grannylauncher.core.Tour.Step.KEEP_TRIAL) {
            // "Maradjon bekapcsolva": a dontes megszuletett, az X mar ne csinalja vissza.
            preferences.tourEnabledTrial = false
        }
        if (next == null) endTour() else showTourStep(next)
    }

    /**
     * Csak a zseblámpa/kamera kérdésnél van második gomb: „Kapcsold ki”. Ez sem
     * zárja le a bemutatót — kikapcsolja a kettőt, és jön a következő lépés.
     */
    private fun tourSecondary() {
        val step = tourStep ?: return
        if (step != hu.steintyqsou.grannylauncher.core.Tour.Step.KEEP_TRIAL) return
        removeTourTrial()
        preferences.tourEnabledTrial = false
        tourPrimary()
    }

    /**
     * A zseblámpa ki, a Kamera csempe le a kezdőlapról. Később a kamera úgy
     * vehető fel újra, mint bármelyik másik csempe (Kezdőlap szerkesztése).
     */
    private fun removeTourTrial() {
        viewModel.updateSettings { it.copy(flashEnabled = false) }
        preferences.homeLayout = hu.steintyqsou.grannylauncher.core.HomeLayouts.withoutCamera(preferences.homeLayout)
        (currentFragment() as? HomeFragment)?.reloadLayout()
    }

    /** A bemutató gondozói módba váltott (a fogaskerékhez) — az X ezt visszavonja. */
    private var tourEnabledAdmin = false

    /**
     * A jobb felső X: a bemutató bármikor bezárható. Amit a bemutató kapcsolt
     * be (zseblámpa, kamera, gondozói mód), azt visszaállítja, és a kezdőlapra
     * visz. Nem indul újra — a Beállításokból bármikor újraindítható.
     */
    private fun closeTour() {
        if (tour == null) return
        if (preferences.tourEnabledTrial) removeTourTrial()
        if (tourEnabledAdmin) adminMode = false
        endTour()
        show(Screen.HOME)
    }

    /**
     * A bemutató vége: a fogaskerékre koppintva. A Beállítások már nyitva vannak
     * (gondozói módban) — itt nem lépünk sehova.
     */
    private fun endTour() {
        val overlay = tour ?: return
        tour = null
        tourStep = null
        preferences.tourDone = true
        preferences.tourStep = ""
        preferences.tourEnabledTrial = false
        tourEnabledAdmin = false
        (binding.root as android.view.ViewGroup).removeView(overlay)
        viewModel.demoMode = false
        applyCallWindowFlags(CallHub.current.phase)
        // A kiprobalt zseblampa ne maradjon egve.
        actions.setTorch(false)
    }
    val tourRunning: Boolean get() = tour != null

    fun leaveAdminMode() {
        adminMode = false
        show(Screen.HOME)
    }

    private fun currentFragment() = supportFragmentManager.findFragmentById(R.id.fragment_container)

    private fun overlayFragment() = supportFragmentManager.findFragmentById(R.id.overlay_container)

    fun missingPermissions(): List<String> = REQUIRED_PERMISSIONS.filter {
        checkSelfPermission(it) != android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /** @return igaz, ha volt mit kérni (a párbeszéd feljön) */
    fun requestMissingPermissions(): Boolean {
        val needed = missingPermissions()
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
        return needed.isNotEmpty()
    }

    /** Az a képernyő, ami friss adatot tud kérni magának engedélyváltozás után. */
    interface Refreshable {
        fun refresh()
    }

    companion object {
        const val TAG = "GrannyLauncher"
        const val ADMIN_HOLD_MS = 3_000L

        /** Ennyit var a bemutato kepernyovaltas utan, mielott a gombot megkeresi. */
        private const val TOUR_LAYOUT_DELAY_MS = 400L

        /** Kipróbálós koppintás után ennyivel lép tovább: a gomb előbb végezze el a dolgát. */
        private const val TOUR_TAP_ADVANCE_MS = 900L

        /** A gyorshivo QR-kodjanak merete (keppont). */
        private const val TOUR_QR_PX = 480

        /** Kicsengés közben ennyiszer, ennyit várva próbáljuk a hangszórót. */
        const val DIALING_SPEAKER_TRIES = 10
        const val DIALING_SPEAKER_RETRY_MS = 400L
        private const val LOCK_TAG = "lock"
        private val CALL_SCREENS = setOf(Screen.INCOMING, Screen.IN_CALL)
        // A riasztasok beallitasa tokent es jelszot tarol: csak PIN utan.
        private val ALERT_SCREENS = setOf(
            Screen.SETTINGS_ALERTS, Screen.SETTINGS_CAREGIVERS, Screen.SETTINGS_CAREGIVER,
            Screen.SETTINGS_ALERT_EVENTS, Screen.SETTINGS_ALERT_GROUP, Screen.SETTINGS_TELEGRAM,
            Screen.SETTINGS_TELEGRAM_CHATS, Screen.SETTINGS_MQTT, Screen.SETTINGS_ALERT_FORMAT,
        )

        const val EXTRA_SCREENSHOT_DEMO = "screenshot_demo"
        const val EXTRA_SCREENSHOT_LANG = "screenshot_lang"

        private val EDIT_SCREENS = setOf(
            Screen.HOME_EDIT, Screen.TILE_EDIT, Screen.APPS_PICK, Screen.APPS_ALLOWED,
            Screen.SETTINGS_BRIDGE, Screen.BRIDGE_WEB,
        ) + ALERT_SCREENS
        private const val PIN_TAG = "pin"
        private const val TEXT_INPUT_TAG = "text_input"
        private const val IMAGE_PICKER_TAG = "image_picker"
        private const val COUNTDOWN_TAG = "countdown"

        /** Értesítésből vagy más appból: nyíljanak meg az Üzenetek. */
        const val ACTION_OPEN_MESSAGES = "hu.steintyqsou.grannylauncher.OPEN_MESSAGES"

        /** A képválasztó engedélye: Android 13-tól külön a képekre. */
        val IMAGE_PERMISSION: String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_IMAGES
            else Manifest.permission.READ_EXTERNAL_STORAGE

        val REQUIRED_PERMISSIONS: Array<String> = buildList {
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.WRITE_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.WRITE_CALL_LOG)
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.RECEIVE_MMS)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.ANSWER_PHONE_CALLS)
            add(Manifest.permission.SEND_SMS)
            add(IMAGE_PERMISSION)
            // Uj uzenet hangja: Android 13-tol ertesitest kuldeni is engedely.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }
}
