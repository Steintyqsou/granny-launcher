package hu.steintyqsou.grannylauncher.core

/**
 * Hogyan tartják a telefont — a gyorsulásmérő szöge alapján.
 *
 * A launcher mindig álló helyzetben fut (védett mód), tehát a képernyő nem fordul
 * el. A kamerának és a nézőnek viszont tudnia kell, hogy fektetve tartják: a
 * kamera ebből tudja, milyen tájolással mentse a képet, a néző pedig ebből
 * fordítja el a fekvő képet, hogy kitöltse a képernyőt.
 *
 * A szög az `OrientationEventListener`-é: 0 = álló, 90 = jobbra döntve
 * (az óramutató járásával), 270 = balra.
 */
object Tilt {

    /** Ha a telefon laposan fekszik, a rendszer ezt adja — nincs döntés. */
    const val UNKNOWN = -1

    /**
     * A kamera célforgatása (`Surface.ROTATION_0..3`), a CameraX leírása
     * szerinti sávokkal. Enélkül a fektetve készült kép állóként mentődne.
     */
    fun surfaceRotation(degrees: Int): Int = when (degrees) {
        in 45 until 135 -> 3     // ROTATION_270
        in 135 until 225 -> 2    // ROTATION_180
        in 225 until 315 -> 1    // ROTATION_90
        else -> 0                // ROTATION_0
    }

    /**
     * Mennyivel fordítsa el a néző a tartalmat (fokban), hogy a fektetett
     * telefonon is egyenesen álljon.
     *
     * Fejjel lefelé nem fordít (a régi értéket tartja): úgy senki nem néz
     * képet, csak átmenetileg billen arra a telefon. A sávhatároknál a régi
     * érték marad, hogy a kép ne ugráljon, amíg a kéz kicsit remeg.
     */
    fun contentRotation(degrees: Int, current: Int): Int = when {
        degrees == UNKNOWN -> current
        degrees in 60..120 -> 270
        degrees in 240..300 -> 90
        degrees >= 330 || degrees <= 30 -> 0
        else -> current
    }

    /** 90 vagy 270 fokos fordításnál a szélesség és a magasság helyet cserél. */
    fun isSideways(rotation: Int): Boolean = rotation % 180 != 0
}
