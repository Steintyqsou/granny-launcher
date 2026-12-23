package hu.steintyqsou.grannylauncher.core

/**
 * Haza kell-e lépni egy újonnan érkezett szándékra?
 *
 * A launcher `singleTask`, tehát MINDEN újraindítása ugyanabba a példányba
 * érkezik — a HOME gomb is, és a saját ébresztésünk is, amikor csengéskor
 * előhozzuk a képernyőt. A kettőt meg kell különböztetni, különben a bejövő
 * hívás képernyője egy pillanatra felvillan, és rögtön a kezdőlap váltja fel:
 * a launcher a saját hívásképernyőjét dobja el.
 */
object HomeIntentPolicy {

    /**
     * @param fromHomeButton a szándék a HOME gombtól jött (CATEGORY_HOME)
     * @param phase a hívás állapota
     */
    fun shouldGoHome(fromHomeButton: Boolean, phase: CallPhase): Boolean {
        // Hívás közben semmi nem visz haza. A nagyi épp beszél vagy csengetnek
        // neki; a kezdőlap ilyenkor a rosszabbik válasz minden esetben.
        if (phase != CallPhase.IDLE) return false
        return fromHomeButton
    }

    /**
     * Elalvás után a kezdőlapon ébredjen?
     *
     * Igen — ez a telefon átadásának a pillanata. A gondozó megnyitja a
     * beállításokat vagy az üzeneteket, a telefon elalszik, ő feloldja a
     * zárat, és odaadja. Az a képernyő, ami ott maradt, nem oda való: a nagyi
     * a beállítások közepén kapja kézhez a telefont, és nem tudja, mit lát.
     *
     * Hívás közben nem: a telefon olyankor nem is alszik el magától, de a
     * bekapcsológomb lekapcsolhatja a kijelzőt — a hívásképernyőnek maradnia
     * kell, különben a nagyi elveszti a bontás gombot.
     */
    fun shouldGoHomeAfterSleep(phase: CallPhase): Boolean = phase == CallPhase.IDLE
}
