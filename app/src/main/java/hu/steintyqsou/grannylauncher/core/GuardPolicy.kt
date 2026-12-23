package hu.steintyqsou.grannylauncher.core

/**
 * Az őrző döntései: mit tegyen egy előtérbe jutott ablakkal, mikor legyenek
 * kint az érintést elnyelő csíkok, és melyik gombot nyelje el.
 *
 * A tényleges akadálymentesítési szolgáltatás
 * ([hu.steintyqsou.grannylauncher.guard.GuardService]) csak végrehajt — minden
 * döntés itt van, hogy eszköz nélkül mérhető legyen.
 */
object GuardPolicy {

    const val SYSTEM_UI = "com.android.systemui"

    enum class Verdict {
        /** Maradhat. */
        ALLOW,

        /** Idegen alkalmazás: vissza a launcherre. */
        GO_HOME,

        /** Értesítési sáv, gyorsbeállítások, rendszer-áttekintés: csukjuk vissza. */
        COLLAPSE,
    }

    /**
     * Fut-e a zár. Admin módban (PIN után) szünetel: onnan nyílik a rendszer
     * Beállítások alkalmazása, és az őrző különben azonnal kidobná.
     */
    fun active(lockEnabled: Boolean, adminMode: Boolean): Boolean = lockEnabled && !adminMode

    /**
     * @param isActivity igaz, ha az ablak egy másik alkalmazás Activity-je.
     *   Párbeszédablak, billentyűzet, felugró értesítés NEM az — ezeket nem
     *   dobjuk ki, mert nem visznek ki a launcherből, csak fölé kerülnek.
     */
    fun decide(
        active: Boolean,
        keyguardLocked: Boolean,
        ownPackage: String,
        allowed: Set<String>,
        packageName: String,
        className: String,
        isActivity: Boolean,
    ): Verdict = when {
        !active -> Verdict.ALLOW

        // A rendszer zárképernyője (SIM PIN is) a systemui része. Ha azt
        // csuknánk vissza, a telefont soha nem lehetne feloldani.
        keyguardLocked -> Verdict.ALLOW

        packageName.isEmpty() || packageName == ownPackage -> Verdict.ALLOW

        packageName == SYSTEM_UI ->
            // A hangerő-panel a hangerőgombokra jön elő - a rejtett
            // admin-belépő is azokon van. Nem visz ki sehova.
            if (className.contains("volume", ignoreCase = true)) Verdict.ALLOW
            else Verdict.COLLAPSE

        packageName in allowed -> Verdict.ALLOW

        isActivity -> Verdict.GO_HOME

        else -> Verdict.ALLOW
    }

    /**
     * Elöl van-e egy fehérlistás idegen app. Csak az Activity-váltás billenti
     * át: egy párbeszédablak vagy a billentyűzet nem változtat rajta.
     *
     * @param userAllowed a gondozó fehérlistája (csempék + külön lista). A
     *   rendszer telefonos csomagjai szándékosan nincsenek benne: azok a
     *   launcher hívásképernyője mögött futnak, nem helyette.
     */
    fun foreignAppInFront(
        previous: Boolean,
        ownPackage: String,
        userAllowed: Set<String>,
        packageName: String,
        isActivity: Boolean,
    ): Boolean = when {
        !isActivity -> previous
        packageName == ownPackage -> false
        packageName in userAllowed -> true
        else -> previous
    }

    /**
     * Melyik érintést elnyelő csík legyen kint.
     *
     * @property homeBar idegen (fehérlistás) app van elöl: a navigációs sáv
     *   helyén egy óriási „Vissza / Kezdőlap" sáv. A rendszer apró gombjai
     *   helyett ezt remegő kézzel is el lehet találni — és ez az egyetlen út
     *   vissza, mert a rendszer sávja le van takarva.
     */
    data class Strips(
        val top: Boolean,
        val bottom: Boolean,
        val homeBar: Boolean = false,
        /** A haza-sáv vékony változata: a rendszer gombsávja HELYÉN, az appból nem takar ki semmit. */
        val homeBarThin: Boolean = false,
    )

    /**
     * Az alsó sáv módja (Kezelés → Alsó sáv).
     *
     * Rendszergazdai jog nélkül más alkalmazás ablakát nem lehet összenyomni:
     * egy sáv csak TAKARNI tud. Helyet csak a rendszer gombsávja ad — a
     * [THIN] pontosan oda kerül, a [LARGE] nagy gombjai viszont az app aljából
     * is kitakarnak.
     */
    enum class BottomBar {
        /** Nincs sáv: a rendszer gombjai (◁ ○ □) látszanak és működnek. */
        OFF,

        /** Vékony Vissza / Kezdőlap a gombsáv helyén, idegen appban. */
        THIN,

        /** Óriási Vissza / Kezdőlap idegen appban, és a gombsáv letakarva. */
        LARGE,
    }

    /**
     * A felső csík az állapotsort takarja (nem lehet lehúzni), az alsó a
     * navigációs sávot (a Vissza/Kezdőlap/Áttekintés gomb halott).
     *
     * Hívás alatt az alsó csík NEM lehet kint: ilyenkor a launcher maga rejti el
     * a navigációs sávot, a hívásképernyő lenyúlik a képernyő aljáig, és a csík
     * pont a bontás gombot takarná le.
     */
    fun strips(
        active: Boolean,
        callPhase: CallPhase,
        hasNavigationBar: Boolean,
        foreignAppInFront: Boolean = false,
        topStrip: Boolean = true,
        bottomBar: BottomBar = BottomBar.LARGE,
    ): Strips {
        val idle = callPhase == CallPhase.IDLE
        // A haza-sav fizikai gombos keszuleken is kell: ott a rendszer Kezdolap
        // gombja ugyan mukodik, de apro, es a nagyi nem tudja, melyik az.
        val homeBar = active && idle && foreignAppInFront && bottomBar != BottomBar.OFF
        return Strips(
            top = active && topStrip,
            bottom = active && hasNavigationBar && idle && !homeBar && bottomBar == BottomBar.LARGE,
            homeBar = homeBar,
            homeBarThin = homeBar && bottomBar == BottomBar.THIN,
        )
    }

    /**
     * A kijutást szolgáló gombok (fizikai vagy injektált billentyűként).
     * A hangerő és a Vissza NINCS köztük: a hangerő a rejtett admin-belépő, a
     * Vissza-t a launcher maga kezeli ([BackPolicy]).
     */
    val BLOCKED_KEYS: Set<Int> = setOf(
        187, // KEYCODE_APP_SWITCH
        82, // KEYCODE_MENU
        84, // KEYCODE_SEARCH
        219, // KEYCODE_ASSIST
        231, // KEYCODE_VOICE_ASSIST
        83, // KEYCODE_NOTIFICATION
        280, // KEYCODE_SYSTEM_NAVIGATION_UP
        281, // KEYCODE_SYSTEM_NAVIGATION_DOWN
        282, // KEYCODE_SYSTEM_NAVIGATION_LEFT
        283, // KEYCODE_SYSTEM_NAVIGATION_RIGHT
    )

    fun blocksKey(active: Boolean, keyCode: Int): Boolean = active && keyCode in BLOCKED_KEYS
}
