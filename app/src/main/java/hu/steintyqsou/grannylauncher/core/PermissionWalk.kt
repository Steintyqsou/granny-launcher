package hu.steintyqsou.grannylauncher.core

/**
 * Az „Engedélyek megadása" sor: végigkéri, ami hiányzik, egymás után.
 *
 * Minden lépés egy rendszer-párbeszéd vagy rendszerbeállítás; visszatérve jön a
 * következő. Egy körben mindegyiket CSAK EGYSZER kérjük: ha a gondozó valamit
 * elutasít, a párbeszéd különben újra meg újra feljönne, és a beállításokból
 * nem lehetne kijutni.
 */
object PermissionWalk {

    /** A sorrend a fontosság: hívás és névjegyek nélkül semmi nem megy. */
    enum class Step {
        /** Futásidejű engedélyek (névjegyek, hívás, SMS…), egy párbeszédben. */
        RUNTIME,

        /** Alapértelmezett telefon-alkalmazás: pontos vonalidő, hívásvezérlés. */
        DIALER,

        /** Alapértelmezett SMS-alkalmazás: SMS és MMS fogadása, küldése. */
        SMS,

        /** Őrző (akadálymentesítés): enélkül nincs zár. */
        GUARD,

        /** Akkumulátor-mentesség: alvó telefonnál is jöjjön a rádiós gomb. */
        BATTERY,
    }

    /** A következő hiányzó lépés, amit ebben a körben még nem kértünk; `null`: kész. */
    fun next(missing: Set<Step>, asked: Set<Step>): Step? =
        Step.values().firstOrNull { it in missing && it !in asked }
}
