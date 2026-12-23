package hu.steintyqsou.grannylauncher.core

/**
 * Az alkalmazás-fehérlista: mit nyithat meg a nagyi a launcheren kívül.
 *
 * Két forrásból áll össze:
 *  - a kezdőlap APP csempéi (ami gombként ott van, az nyilván megnyitható);
 *  - a gondozó külön listája: csempe nélkül engedélyezett appok. Ez akkor kell,
 *    ha egy engedélyezett app egy MÁSIK appot nyit meg (pl. a WhatsApp a
 *    kamerát) — enélkül az őrző azt is visszadobná.
 *
 * Minden más idegen Activity-t az őrző visszaküld a kezdőlapra.
 */
object AppWhitelist {

    /**
     * Ezeket akkor sem engedjük fehérlistára, ha a gondozó kéri: a zárat
     * maguk bontanák le. A Beállításokból kikapcsolható az őrző, egy másik
     * kezdőképernyőről pedig nincs visszaút. A Beállítások admin módban (PIN
     * után) amúgy is elérhető — oda nem kell fehérlista.
     */
    val FORBIDDEN: Set<String> = setOf(
        "com.android.settings",
        "com.android.systemui",
        "com.android.vending.billing",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.documentsui",
    )

    /**
     * Felvehető-e a csomag. A más kezdőképernyők (`isHomeApp`) is tiltottak:
     * onnan a nagyi nem jutna vissza.
     */
    fun canAllow(packageName: String, ownPackage: String, isHomeApp: Boolean): Boolean =
        packageName.isNotBlank() &&
            packageName != ownPackage &&
            packageName !in FORBIDDEN &&
            !isHomeApp

    /**
     * Az őrzőnek átadott teljes engedélyezett halmaz (a rendszer saját
     * csomagjai nélkül — azokat a [LockPolicy] teszi hozzá). A tiltottak
     * akkor is kiszűrődnek, ha egy régebbi mentésben bent maradtak.
     */
    fun userAllowed(homeApps: Set<String>, extra: Set<String>, ownPackage: String): Set<String> =
        (homeApps + extra).filterTo(mutableSetOf()) {
            it.isNotBlank() && it != ownPackage && it !in FORBIDDEN
        }
}
