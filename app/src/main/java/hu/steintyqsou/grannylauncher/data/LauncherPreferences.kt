package hu.steintyqsou.grannylauncher.data

import android.content.Context
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.core.PinCodec

/**
 * A launcher tartós beállításai. A PIN csak hashelve kerül ide — nyílt PIN
 * sosem íródik lemezre, és a mentésből is ki van zárva.
 */
class LauncherPreferences(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun read(): LauncherSettings = LauncherSettings(
        sosName = prefs.getString(KEY_SOS_NAME, LauncherSettings.DEFAULT_SOS_NAME)
            ?: LauncherSettings.DEFAULT_SOS_NAME,
        sosNumber = prefs.getString(KEY_SOS_NUMBER, LauncherSettings.DEFAULT_SOS_NUMBER)
            ?: LauncherSettings.DEFAULT_SOS_NUMBER,
        sosCountdownSeconds = prefs.getInt(KEY_SOS_COUNTDOWN, LauncherSettings.DEFAULT_COUNTDOWN),
        autoAnswerNames = prefs.getStringSet(KEY_AUTO_ANSWER, emptySet()).orEmpty().toSet(),
        autoAnswerCountdownSeconds =
            prefs.getInt(KEY_AUTO_ANSWER_COUNTDOWN, LauncherSettings.DEFAULT_COUNTDOWN),
        autoSpeaker = prefs.getBoolean(KEY_AUTO_SPEAKER, false),
        flashEnabled = prefs.getBoolean(KEY_FLASH, false),
        mmsSendEnabled = prefs.getBoolean(KEY_MMS_SEND, true),
        systemKeyboard = prefs.getBoolean(KEY_SYSTEM_KEYBOARD, false),
        dialpadLetters = prefs.getBoolean(KEY_DIALPAD_LETTERS, true),
        longPressMode = prefs.getBoolean(KEY_LONG_PRESS, false),
        longPressMillis = prefs.getLong(KEY_LONG_PRESS_MS, LauncherSettings.DEFAULT_LONG_PRESS_MS),
        lockEnabled = prefs.getBoolean(KEY_LOCK, true),
        lockScreenEnabled = prefs.getBoolean(KEY_LOCK_SCREEN, true),
        topStripEnabled = prefs.getBoolean(KEY_TOP_STRIP, true),
        backAlwaysHome = prefs.getBoolean(KEY_BACK_HOME, true),
        // Regi telepitesnel, ahol mar van betanitott gomb, a hid alapbol be van kapcsolva.
        bridgeEnabled = prefs.getBoolean(KEY_BRIDGE_ENABLED, remoteBindings.isNotEmpty()),
        bottomBar = runCatching {
            hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.valueOf(prefs.getString(KEY_BOTTOM_BAR, null).orEmpty())
        }.getOrDefault(hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.OFF),
        fingerScrollEnabled = prefs.getBoolean(KEY_FINGER_SCROLL, true),
        touchGuardEnabled = prefs.getBoolean(KEY_TOUCH_GUARD, false),
        radioAddress = prefs.getString(KEY_RADIO_ADDRESS, LauncherSettings.DEFAULT_RADIO_ADDRESS)
            ?: LauncherSettings.DEFAULT_RADIO_ADDRESS,
        radioPort = prefs.getInt(KEY_RADIO_PORT, LauncherSettings.DEFAULT_RADIO_PORT),
        radioPowerSaving = prefs.getBoolean(KEY_RADIO_POWER, false),
        outgoingDelayEnabled = prefs.getBoolean(KEY_OUTGOING_DELAY, false),
        outgoingDelaySeconds = prefs.getInt(
            KEY_OUTGOING_DELAY_SEC,
            hu.steintyqsou.grannylauncher.core.OutgoingCallDelay.DEFAULT_SECONDS,
        ),
    )

    fun write(settings: LauncherSettings) {
        prefs.edit()
            .putString(KEY_SOS_NAME, settings.sosName)
            .putString(KEY_SOS_NUMBER, settings.sosNumber)
            // A getStringSet ugyanazt a peldanyt adja vissza, amit a prefs tarol;
            // azt modositva es visszateve a valtozas nemán elveszne.
            .putInt(KEY_SOS_COUNTDOWN, settings.sosCountdownSeconds)
            .putStringSet(KEY_AUTO_ANSWER, HashSet(settings.autoAnswerNames))
            .putInt(KEY_AUTO_ANSWER_COUNTDOWN, settings.autoAnswerCountdownSeconds)
            .putBoolean(KEY_AUTO_SPEAKER, settings.autoSpeaker)
            .putBoolean(KEY_FLASH, settings.flashEnabled)
            .putBoolean(KEY_MMS_SEND, settings.mmsSendEnabled)
            .putBoolean(KEY_SYSTEM_KEYBOARD, settings.systemKeyboard)
            .putBoolean(KEY_DIALPAD_LETTERS, settings.dialpadLetters)
            .putBoolean(KEY_LONG_PRESS, settings.longPressMode)
            .putLong(KEY_LONG_PRESS_MS, settings.longPressMillis)
            .putBoolean(KEY_LOCK, settings.lockEnabled)
            .putBoolean(KEY_LOCK_SCREEN, settings.lockScreenEnabled)
            .putBoolean(KEY_TOP_STRIP, settings.topStripEnabled)
            .putBoolean(KEY_BACK_HOME, settings.backAlwaysHome)
            .putBoolean(KEY_BRIDGE_ENABLED, settings.bridgeEnabled)
            .putString(KEY_BOTTOM_BAR, settings.bottomBar.name)
            .putBoolean(KEY_FINGER_SCROLL, settings.fingerScrollEnabled)
            .putBoolean(KEY_TOUCH_GUARD, settings.touchGuardEnabled)
            .putString(KEY_RADIO_ADDRESS, settings.radioAddress)
            .putInt(KEY_RADIO_PORT, settings.radioPort)
            .putBoolean(KEY_RADIO_POWER, settings.radioPowerSaving)
            .putBoolean(KEY_OUTGOING_DELAY, settings.outgoingDelayEnabled)
            .putInt(KEY_OUTGOING_DELAY_SEC, settings.outgoingDelaySeconds)
            .apply()
    }

    /** Változásfigyelő (az őrző ebből tudja, hogy újra kell rajzolnia a sávokat). A visszaadott értéket meg kell tartani. */
    fun listen(onChange: () -> Unit): android.content.SharedPreferences.OnSharedPreferenceChangeListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
            .also { prefs.registerOnSharedPreferenceChangeListener(it) }

    fun unlisten(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    val hasPin: Boolean
        get() = !prefs.getString(KEY_PIN, null).isNullOrEmpty()

    /**
     * A választott nyelv kódja (`hu`, `en`); üres, ha még nem választottak.
     * A felület szövegeit a rendszer (AppCompat) váltja; ez a kódban előálló
     * szövegekhez kell (időcímke, ábécé, billentyűzet).
     */
    var language: String
        get() = prefs.getString(KEY_LANGUAGE, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    /** A launcher nyelve; választás előtt a telefoné, ha támogatott, különben magyar. */
    fun appLanguage(): hu.steintyqsou.grannylauncher.core.AppLanguage =
        hu.steintyqsou.grannylauncher.core.AppLanguage.of(language.ifBlank { java.util.Locale.getDefault().language })

    /** Végigment-e már a telepítés utáni bevezetőn. */
    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    /** Végigment-e a kötelező bemutatón. Amíg nem, minden indításkor folytatódik. */
    var tourDone: Boolean
        get() = prefs.getBoolean(KEY_TOUR_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_TOUR_DONE, value).apply()

    /** A bemutató kapcsolta be a zseblámpát és a kamerát (bezáráskor ezt visszavonja). */
    var tourEnabledTrial: Boolean
        get() = prefs.getBoolean(KEY_TOUR_TRIAL, false)
        set(value) = prefs.edit().putBoolean(KEY_TOUR_TRIAL, value).apply()

    /** A bemutató lépése — újraindítás után innen folytatja. */
    var tourStep: String
        get() = prefs.getString(KEY_TOUR_STEP, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_TOUR_STEP, value).apply()

    /** Hol tart a bevezető (lépés neve) — újraindítás vagy elalvás után innen folytatja. */
    var onboardingStep: String
        get() = prefs.getString(KEY_ONBOARDING_STEP, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_ONBOARDING_STEP, value).apply()

    /**
     * A rádiós gombok hozzárendelései.
     *
     * Nem a [LauncherSettings] része: lista, és a beállítás-képernyőnek nem
     * kell minden gombot magával cipelnie minden újrarajzoláskor.
     */
    var remoteBindings: List<hu.steintyqsou.grannylauncher.core.RemoteBinding>
        get() = hu.steintyqsou.grannylauncher.core.RemoteBindings.decode(
            prefs.getString(KEY_RADIO_BINDINGS, null)
        )
        set(value) {
            prefs.edit()
                .putString(KEY_RADIO_BINDINGS, hu.steintyqsou.grannylauncher.core.RemoteBindings.encode(value))
                .apply()
        }

        fun setPin(pin: String) = prefs.edit().putString(KEY_PIN, PinCodec.hash(pin)).apply()

    /** Ha nincs beállított PIN, semmi nem nyit — a hívó ilyenkor előbb beállíttat egyet. */
    fun checkPin(pin: String): Boolean {
        val stored = prefs.getString(KEY_PIN, null) ?: return false
        return PinCodec.verify(pin, stored)
    }


    /**
     * A kezdőlap csempéi (sorrend, szín, felirat, méret). Sérült vagy hiányzó
     * mentésnél az alap kezdőlap jön — lásd [hu.steintyqsou.grannylauncher.core.HomeLayouts.fromJson].
     */
    var homeLayout: hu.steintyqsou.grannylauncher.core.HomeLayout
        get() = hu.steintyqsou.grannylauncher.core.HomeLayouts.fromJson(prefs.getString(KEY_HOME_LAYOUT, null))
        set(value) {
            prefs.edit()
                .putString(KEY_HOME_LAYOUT, hu.steintyqsou.grannylauncher.core.HomeLayouts.toJson(value))
                .apply()
        }

    /** Csempe nélkül engedélyezett alkalmazások (lásd [hu.steintyqsou.grannylauncher.core.AppWhitelist]). */
    var extraAllowedApps: Set<String>
        get() = prefs.getStringSet(KEY_EXTRA_APPS, emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet(KEY_EXTRA_APPS, HashSet(value)).apply()

    /** A megjelölt („Mentett") üzenetek kulcsai. */
    val savedMessageKeys: Set<String>
        get() = prefs.getStringSet(KEY_SAVED_MESSAGES, emptySet()).orEmpty()

    fun toggleSavedMessage(key: String) {
        val next = savedMessageKeys.toMutableSet()
        if (!next.remove(key)) next.add(key)
        prefs.edit().putStringSet(KEY_SAVED_MESSAGES, HashSet(next)).apply()
    }

    /**
     * Amit a launcherben már megnyitottunk. A rendszer SMS-adatbázisába írni
     * csak az alapértelmezett üzenetküldő app tud, ezért az „elolvastam" tényt
     * itt tartjuk nyilván.
     */
    val readMessageKeys: Set<String>
        get() = prefs.getStringSet(KEY_READ_MESSAGES, emptySet()).orEmpty()

    fun markMessageRead(key: String) {
        val next = readMessageKeys.toMutableSet()
        if (next.add(key)) {
            prefs.edit().putStringSet(KEY_READ_MESSAGES, HashSet(next)).apply()
        }
    }


    /** A riasztások beállítása (gondozók, események, csatornák) — lásd [hu.steintyqsou.grannylauncher.core.alert.AlertConfig]. */
    var alertConfig: hu.steintyqsou.grannylauncher.core.alert.AlertConfig
        get() = hu.steintyqsou.grannylauncher.core.alert.AlertConfig.fromJson(prefs.getString(KEY_ALERTS, null))
        set(value) = prefs.edit().putString(KEY_ALERTS, value.toJson()).apply()

    /**
     * A híd jelszava, ahogy a telefon tudja: ezzel írja alá a beállító
     * parancsot. Csak a telefonon marad (a fájl ki van zárva a mentésből).
     */
    var bridgePassword: String
        get() = prefs.getString(KEY_BRIDGE_PASS, null) ?: hu.steintyqsou.grannylauncher.core.BridgeProtocol.DEFAULT_PASSWORD
        set(value) = prefs.edit().putString(KEY_BRIDGE_PASS, value).apply()

    /** Az MQTT kliensazonosító: telepítésenként állandó, különben a bróker két telefont egynek látna. */
    val mqttClientId: String
        get() = prefs.getString(KEY_MQTT_CLIENT, null) ?: ("granny-" + java.util.UUID.randomUUID().toString().take(12))
            .also { prefs.edit().putString(KEY_MQTT_CLIENT, it).apply() }

    private companion object {
        const val FILE_NAME = "granny_launcher"
        const val KEY_ALERTS = "alerts"
        const val KEY_BRIDGE_PASS = "bridge_password"
        const val KEY_MQTT_CLIENT = "mqtt_client_id"
        const val KEY_RADIO_POWER = "radio_power_mode"
        const val KEY_TOP_STRIP = "top_strip"
        const val KEY_BACK_HOME = "back_always_home"
        const val KEY_BRIDGE_ENABLED = "bridge_enabled"
        const val KEY_BOTTOM_BAR = "bottom_bar"
        const val KEY_PIN = "pin_hash"
        const val KEY_LANGUAGE = "language"
        const val KEY_ONBOARDING_DONE = "onboarding_done"
        const val KEY_ONBOARDING_STEP = "onboarding_step"
        const val KEY_TOUR_DONE = "tour_done"
        const val KEY_TOUR_STEP = "tour_step"
        const val KEY_TOUR_TRIAL = "tour_trial"
        const val KEY_SOS_NAME = "sos_name"
        const val KEY_SOS_NUMBER = "sos_number"
        const val KEY_AUTO_ANSWER = "auto_answer_names"
        const val KEY_SOS_COUNTDOWN = "sos_countdown_seconds"
        const val KEY_AUTO_ANSWER_COUNTDOWN = "auto_answer_countdown_seconds"
        const val KEY_AUTO_SPEAKER = "auto_speaker"
        const val KEY_FLASH = "flash_enabled"
        const val KEY_MMS_SEND = "mms_send_enabled"
        const val KEY_SYSTEM_KEYBOARD = "system_keyboard"
        const val KEY_DIALPAD_LETTERS = "dialpad_letters"
        const val KEY_LONG_PRESS = "long_press_mode"
        const val KEY_LONG_PRESS_MS = "long_press_ms"
        const val KEY_LOCK = "lock_enabled"
        const val KEY_LOCK_SCREEN = "lock_screen_enabled"
        const val KEY_FINGER_SCROLL = "finger_scroll_enabled"
        const val KEY_TOUCH_GUARD = "touch_guard"
        const val KEY_RADIO_ADDRESS = "radio_address"
        const val KEY_RADIO_PORT = "radio_port"
        const val KEY_RADIO_BINDINGS = "radio_bindings"
        const val KEY_OUTGOING_DELAY = "outgoing_delay"
        const val KEY_OUTGOING_DELAY_SEC = "outgoing_delay_sec"
        const val KEY_SAVED_MESSAGES = "saved_messages"
        const val KEY_READ_MESSAGES = "read_messages"
        const val KEY_HOME_LAYOUT = "home_layout"
        const val KEY_EXTRA_APPS = "extra_allowed_apps"
    }
}
