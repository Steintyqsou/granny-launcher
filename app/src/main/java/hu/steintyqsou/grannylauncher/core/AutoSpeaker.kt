package hu.steintyqsou.grannylauncher.core

/**
 * Mikor kapcsoljon magától kihangosításra a launcher.
 *
 * Két eset vonja maga után, és csak ez a kettő:
 *  - az **automatikus hívásfogadás** (a telefon ilyenkor nincs a fülhöz emelve),
 *  - a **SOS-hívás** (segítségkéréskor a nagyi nem tartja a füléhez a telefont).
 * Kézzel felvett hívásnál csak akkor, ha a beállításokban kérték.
 *
 * Az időzítés attól számít, amikor a MÁSIK FÉL FELVETTE — nem a fogadás
 * gombtól, és kimenő hívásnál nem a tárcsázástól: a rendszer a
 * hívás felépülésekor maga állítja be a hangútvonalat, és az addig átkapcsolt
 * hangszórót visszaállítja fülhallgatóra. Korábban átkapcsolva a hívás
 * felvenné magát, és néma maradna — kivétel és logsor nélkül.
 */
object AutoSpeaker {

    /**
     * Ennyivel a vonal létrejötte UTÁN kapcsolunk hangszóróra.
     *
     * Egy másodperc: a rendszer a hívás felépülésekor maga állítja be a
     * hangútvonalat, és az azelőtt átkapcsolt hangszórót visszaállítja
     * fülhallgatóra — ezért kell várni. Három másodperc viszont hosszú csend
     * volt: a nagyi már beleszólt a telefonba, és a másik fél nem hallotta.
     */
    const val DELAY_MS = 1_000L

    enum class Action {
        /** Ütemezz kihangosítást [DELAY_MS] múlva. */
        SCHEDULE,

        /** Vond vissza a korábbi ütemezést — nincs már mit kihangosítani. */
        CANCEL,

        NOTHING,
    }

    /**
     * @param requested kérte-e valaki (automatikus fogadás vagy SOS)
     * @param alreadyScheduled fut-e már ütemezés
     */
    fun decide(phase: CallPhase, requested: Boolean, alreadyScheduled: Boolean): Action = when {
        // A hivas veget ert: a fuggoben levo kapcsolast vissza kell vonni, kulonben
        // harom masodperccel a lerakas UTAN bekapcsolna a hangszoro.
        phase == CallPhase.IDLE -> if (alreadyScheduled) Action.CANCEL else Action.NOTHING

        phase == CallPhase.ACTIVE && requested && !alreadyScheduled -> Action.SCHEDULE

        else -> Action.NOTHING
    }

    /**
     * Kimenő hívásnál a KICSENGÉS a hívás kezdete: már ott kapcsoljunk?
     *
     * Igen. A nagyi elindítja a hívást, és leteszi a telefont maga elé — ha
     * csak a felvétel után kapcsolna a hangszóró, a kicsengést nem hallaná, és
     * nem tudná, történik-e egyáltalán valami.
     *
     * Ez NEM váltja ki a vonal létrejötte utáni kapcsolást: a rendszer a hívás
     * felépülésekor maga állítja be a hangútvonalat, és az itt bekapcsolt
     * hangszórót visszaállítaná fülhallgatóra. Ezért kapcsolunk KÉTSZER —
     * először a kicsengésnél (hogy legyen mit hallani), majd a vonal
     * létrejötte után újra ([DELAY_MS]).
     *
     * @param alreadyOn igaz, ha ebben a hívásban a kicsengésnél már kapcsoltunk
     */
    fun switchNowForDialing(phase: CallPhase, requested: Boolean, alreadyOn: Boolean): Boolean =
        phase == CallPhase.DIALING && requested && !alreadyOn

    /**
     * Csengéskor még nem kapcsolunk: bejövő hívásnál nincs vonal, amin bármit
     * hallani lehetne. Kicsengésnél viszont IGEN — lásd [switchNowForDialing].
     */
    fun shouldWait(phase: CallPhase): Boolean =
        phase != CallPhase.ACTIVE && phase != CallPhase.DIALING
}
