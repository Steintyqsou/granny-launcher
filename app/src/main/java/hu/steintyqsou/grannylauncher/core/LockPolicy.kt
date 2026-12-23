package hu.steintyqsou.grannylauncher.core

/**
 * A védett mód-állapot eldöntése. A zárat az őrző akadálymentesítési szolgáltatás
 * ([hu.steintyqsou.grannylauncher.guard.GuardService]) tartja; ami itt van, az a
 * döntés maga, hogy tesztelhető legyen eszköz nélkül is.
 *
 * Rendszergazdai jog SZÁNDÉKOSAN nem kell: adb és gyári
 * visszaállítás nélkül kell telepíthetőnek lennie.
 */
enum class LockState {
    /** Az őrző fut: a launcherből nem lehet kilépni. */
    LOCKED,

    /** Az őrző nincs bekapcsolva: a launcher működik, de nem zár le semmit. */
    UNMANAGED,
}

object LockPolicy {

    fun stateOf(guardRunning: Boolean): LockState =
        if (guardRunning) LockState.LOCKED else LockState.UNMANAGED

    /**
     * A telefonálás SZOLGÁLTATÁSAI. Ha az őrző ezeket kidobná, a készülék
     * csengene, de a hívás rendszer-párbeszédei (SIM, segélyhívás) nem
     * jöhetnének elő.
     */
    val TELEPHONY_PACKAGES: Set<String> = setOf(
        "com.android.server.telecom",
        "com.android.phone",
    )

    /**
     * A rendszer tárcsázójának FELÜLETE. Szándékosan NINCS az engedélyezettek
     * között: a hívást a launcher saját, nagybetűs képernyője kezeli, és a
     * megszokott hívásfelület fölé ugrása pont azt a zavart okozná, amit el
     * akarunk kerülni.
     */
    val DIALER_UI_PACKAGES: Set<String> = setOf(
        "com.android.dialer",
        "com.android.incallui",
        "com.google.android.dialer",
    )

    /**
     * A rendszer párbeszédei, amelyek nélkül a launcher maga sem működne: az
     * engedélykérés (első indításkor ezt kéri), és a szerepkör-választók
     * (`android` = a kezdőképernyő-választó).
     */
    val SYSTEM_DIALOG_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        // A galeria torlesenek megerositese (mas app altal keszitett kepnel):
        // ezt a mediatar kerdezi meg, nelkule a kuka nem tudna torolni.
        "com.android.providers.media",
        "com.android.providers.media.module",
        "com.google.android.providers.media.module",
    )

    /**
     * Az őrző által megtűrt csomagok. A saját csomag mindig benne van —
     * nélküle a launcher önmagát dobná ki, végtelen körben.
     */
    fun allowedPackages(ownPackage: String, extra: Set<String> = emptySet()): Set<String> =
        setOf(ownPackage) + TELEPHONY_PACKAGES + SYSTEM_DIALOG_PACKAGES + extra

    /**
     * Bekapcsoljuk-e a zárat a launcher megnyitásakor?
     *
     * Igen, mindig — ha az őrző egyáltalán fut. A védett mód nem egy beállítás,
     * amit el lehet felejteni kikapcsolva hagyni: ha a launcher elindul, akkor
     * a telefon zárva van. A kijárat a kezdőlap ház ikonja (admin módban).
     *
     * A korábbi működésben a mentett `lockEnabled = false` némán túlélte az
     * újraindítást is: a telefon zár nélkül indult, és ez pont akkor derült
     * ki, amikor már oda volt adva.
     */
    fun shouldLockOnStart(state: LockState): Boolean = state != LockState.UNMANAGED
}
