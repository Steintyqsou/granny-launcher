package hu.steintyqsou.grannylauncher.core

/**
 * A beállítások képernyő tartalma egy értékben. Azért adat és nem szétszórt
 * SharedPreferences-hívás, hogy a belőle következő UI-döntések tesztelhetők
 * legyenek eszköz nélkül.
 */
data class LauncherSettings(
    val sosName: String = DEFAULT_SOS_NAME,
    val sosNumber: String = DEFAULT_SOS_NUMBER,
    val sosCountdownSeconds: Int = DEFAULT_COUNTDOWN,
    val autoAnswerNames: Set<String> = emptySet(),
    val autoAnswerCountdownSeconds: Int = DEFAULT_COUNTDOWN,
    val autoSpeaker: Boolean = false,
    val flashEnabled: Boolean = false,
    /** Kép küldése üzenetben (MMS). Kikapcsolva a Kép küldése gomb sem látszik; fogadni így is lehet. */
    val mmsSendEnabled: Boolean = true,
    /** A telefon billentyuzete a sajat helyett (lasd KeyboardChoice: nehany nyelvnel kotelezo). */
    val systemKeyboard: Boolean = false,
    val dialpadLetters: Boolean = true,
    /**
     * Hosszú gombnyomás mód: a nagy műveleti gombok csak nyomva tartásra
     * indulnak el. Remegő kéznél vagy zsebben tartott telefonnál ez az, ami
     * megakadályozza a véletlen hívást.
     */
    val longPressMode: Boolean = false,
    val longPressMillis: Long = DEFAULT_LONG_PRESS_MS,
    val lockEnabled: Boolean = true,
    /** Zárképernyő: a képernyő felébresztése után három sarok sorrendben. */
    val lockScreenEnabled: Boolean = true,
    /** Felső fekete csík: az értesítési sáv nem húzható le. */
    val topStripEnabled: Boolean = true,
    /** A Vissza sáv mindig a kezdőlapra visz (alap); kikapcsolva egy lépést lép vissza. */
    val backAlwaysHome: Boolean = true,
    /** A rádiós híd használata. Kikapcsolva nincs figyelés, ikon, figyelmeztetés, riasztás. */
    val bridgeEnabled: Boolean = false,
    /** Alsó sáv idegen appban — lásd [GuardPolicy.BottomBar]. */
    val bottomBar: GuardPolicy.BottomBar = GuardPolicy.BottomBar.OFF,
    /**
     * Ujjal húzásra görgessenek-e a listák.
     *
     * Kikapcsolva csak a ▲/▼ gombok visznek. A véletlen húzás elmozdítja a
     * képet, és a nagyi nem érti, hova tűnt, amit épp nézett — ez a kapcsoló
     * pontosan ezt szünteti meg.
     */
    val fingerScrollEnabled: Boolean = true,
    /**
     * Véletlen érintés elleni védelem.
     *
     * Amíg a telefon tetején lévő közelségérzékelő le van takarva (zseb, táska,
     * fülhöz emelt telefon), a képernyő nem fogad koppintást. Alapból KI van
     * kapcsolva: egy szokatlan érzékelővel a telefon képernyője használhatatlan
     * lenne, és ezt a felhasználó nem tudná mire vélni — ezért ez tudatos
     * döntés legyen, ne meglepetés.
     */
    val touchGuardEnabled: Boolean = false,
    /**
     * A képernyőről indított hívás késleltetése — lásd [OutgoingCallDelay].
     * Csak a képernyőről indított hívásra vonatkozik.
     */
    val outgoingDelayEnabled: Boolean = false,
    val outgoingDelaySeconds: Int = OutgoingCallDelay.DEFAULT_SECONDS,
    /**
     * A rádiós híd címe. Üresen minden feladó jó; megadva CSAK erről a címről
     * fogadunk el kódot — a portra bárki küldhet, aki ugyanazon a Wi-Fi-n van.
     */
    val radioAddress: String = DEFAULT_RADIO_ADDRESS,
    val radioPort: Int = DEFAULT_RADIO_PORT,
    /**
     * Takarékos rádió-figyelés: a processzor elalhat, a hídnál ritkábban
     * jelentkezünk (a rendszer ébresztőjével). Kevesebb akku, de mély alvásban
     * a jelentkezések percekre ritkulhatnak — a hídnak ehhez hosszabb
     * emlékezet kell (firmware). Alapból KI: a segélygomb megbízhatósága előbb van.
     */
    val radioPowerSaving: Boolean = false,
) {
    fun autoAnswers(name: String): Boolean = name in autoAnswerNames

    /** A SOS-szám nélkül a segítségkérés gomb hazudna — ilyenkor le kell tiltani. */
    val sosUsable: Boolean get() = sosNumber.isNotBlank()

    companion object {
        const val DEFAULT_SOS_NAME = "Segítség"
        const val DEFAULT_SOS_NUMBER = ""
        const val DEFAULT_COUNTDOWN = 10
        const val DEFAULT_LONG_PRESS_MS = 700L
        const val MIN_LONG_PRESS_MS = 300L
        const val MAX_LONG_PRESS_MS = 3000L

        /** A híd alapértelmezett AP-címe és portja (lásd a híd README-jét). */
        const val DEFAULT_RADIO_ADDRESS = "192.168.4.1"
        const val DEFAULT_RADIO_PORT = 5005
    }
}

/**
 * Kiket lehet felvenni az automatikus fogadás listájára.
 *
 * MINDENKIT a névjegyzékből — korábban csak a kedvenceket, azok híján pedig az
 * első 8 névjegyet: a család többi tagja egyszerűen nem volt a listán, és semmi
 * nem jelezte, hogy le van vágva. A kedvencek elöl, mert őket keresik a
 * leggyakrabban; a sorrend egyébként állandó, hogy egy kapcsolás után ne
 * ugráljon a lista.
 *
 * Névre szűrünk, mert a beállítás is névvel tárolja: ugyanaz a név két számmal
 * két sor lenne, de egy kapcsoló.
 */
object AutoAnswerCandidates {

    fun of(favorites: List<Contact>, contacts: List<Contact>): List<Contact> =
        (favorites + contacts)
            .filter { it.name.isNotBlank() }
            .distinctBy { it.name }
}
