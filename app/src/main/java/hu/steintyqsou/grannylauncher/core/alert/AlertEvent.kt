package hu.steintyqsou.grannylauncher.core.alert

/**
 * Minden esemény, amiről a launcher a gondozóknak szólni tud.
 *
 * Mindegyik külön kapcsolható (Beállítások → Riasztások). A kompakt kód
 * nyelvenként más ([codeHu], [codeEn]), és KÉT-HÁROM betű: egy SMS-be sok
 * belefér, és a későbbi visszafordító alkalmazás ebből a táblából dolgozik —
 * ezért a kódokat NEM szabad átírni, csak újat hozzáadni.
 *
 * [defaultOn]: a frissen telepített launcher ezekről szól magától (amint van
 * gondozó). [needsBridgeFirmware]: a híd firmware-ének új változata kell hozzá;
 * addig kapcsolható, de nem jön ilyen esemény.
 */
enum class AlertEvent(
    val codeHu: String,
    val codeEn: String,
    val group: Group,
    val defaultOn: Boolean,
    val needsBridgeFirmware: Boolean = false,
) {
    // --- Akkumulátor és töltés ---
    BATTERY_LOW("AM", "BL", Group.BATTERY, true),
    BATTERY_CRITICAL("AK", "BC", Group.BATTERY, true),
    BATTERY_FULL("AT", "BF", Group.BATTERY, false),
    CHARGER_CONNECTED("TB", "CI", Group.BATTERY, false),
    CHARGER_DISCONNECTED("TL", "CO", Group.BATTERY, false),

    // --- Rádiós híd ---
    BRIDGE_LOST("NJ", "SL", Group.BRIDGE, true),
    BRIDGE_RESTORED("JV", "SR", Group.BRIDGE, true),
    BRIDGE_POWER_LOST("HA", "BP", Group.BRIDGE, false, needsBridgeFirmware = true),
    BRIDGE_POWER_RESTORED("HV", "BR", Group.BRIDGE, false, needsBridgeFirmware = true),
    BRIDGE_BATTERY_LOW("HM", "BB", Group.BRIDGE, false, needsBridgeFirmware = true),
    /** A híd jelszava még a gyári: bárki átállíthatná. */
    BRIDGE_DEFAULTS("GY", "FD", Group.BRIDGE, true, needsBridgeFirmware = true),

    // --- Segítségkérés és hívás ---
    SOS_STARTED("SOS", "SOS", Group.CALLS, true),
    RADIO_SOS("RS", "RS", Group.CALLS, true),
    RADIO_BUTTON("RG", "BT", Group.CALLS, false),
    MISSED_CALL("NH", "MC", Group.CALLS, false),

    // --- Telefon és hálózat ---
    PHONE_BOOTED("UI", "RB", Group.PHONE, true),
    PHONE_SHUTDOWN("KI", "SD", Group.PHONE, true),
    WIFI_LOST("WV", "WL", Group.PHONE, false),
    WIFI_RESTORED("WJ", "WR", Group.PHONE, false),
    AIRPLANE_ON("RM", "AP", Group.PHONE, true),
    AIRPLANE_OFF("RK", "AO", Group.PHONE, false),

    // --- Védelem ---
    GUARD_OFF("OK", "GO", Group.SECURITY, true),
    ADMIN_ENTERED("AD", "AD", Group.SECURITY, false),
    WRONG_PIN("RP", "WP", Group.SECURITY, false),

    // --- Próba ---
    TEST("TE", "TE", Group.SYSTEM, true);

    enum class Group { BATTERY, BRIDGE, CALLS, PHONE, SECURITY, SYSTEM }

    fun code(english: Boolean): String = if (english) codeEn else codeHu

    companion object {
        /** A frissen telepített launcher bekapcsolt eseményei. */
        val DEFAULTS: Set<AlertEvent> = values().filter { it.defaultOn }.toSet()

        /** Kód → esemény (a visszafordító alkalmazásnak és a teszteknek). */
        fun fromCode(code: String, english: Boolean): AlertEvent? =
            values().firstOrNull { it.code(english).equals(code, ignoreCase = true) }
    }
}
