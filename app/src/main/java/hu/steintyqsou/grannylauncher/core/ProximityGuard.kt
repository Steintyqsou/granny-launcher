package hu.steintyqsou.grannylauncher.core

/**
 * Véletlen érintés elleni védelem: amíg a telefon tetején lévő közelségérzékelő
 * le van takarva, a képernyő nem fogad koppintást.
 *
 * Ez az az érzékelő, amit a fülhöz emelt telefonnál is használ a rendszer. Ha a
 * telefon zsebben, táskában vagy a fülhöz szorítva van, minden érintés véletlen
 * — hívás indulhat, üzenet mehet el, a beszélgetést szétvághatja az arc.
 *
 * A döntés SZÁNDÉKOSAN óvatos: kétes mérésnél NEM tiltunk. Egy hibás érzékelő
 * különben használhatatlanná tenné a telefont, és pont az a fajta hiba lenne,
 * amit senki nem tud kitalálni: a képernyő él, csak nem reagál semmire.
 */
object ProximityGuard {

    /**
     * Ennél közelebb már takarásnak számít.
     *
     * Az Androidban két fajta érzékelő van: a bináris (0 vagy a maximum) és a
     * távolságot mérő. Az 5 cm a rendszer saját küszöbe is; a maximummal
     * levágva a bináris érzékelő is helyesen működik.
     */
    const val NEAR_CM = 5f

    /**
     * @param value az érzékelő mérése
     * @param maxRange az érzékelő maximuma (`Sensor.getMaximumRange()`)
     * @param farthestSeen a LEGNAGYOBB eddig látott mérés
     */
    fun isCovered(value: Float, maxRange: Float, farthestSeen: Float = 0f): Boolean {
        // Ertelmetlen meres: NaN vagy negativ tavolsag. Ilyenkor nem tiltunk -
        // inkabb legyen hasznalhato a telefon, mint "biztonsagos" es halott.
        if (value.isNaN() || value < 0f) return false

        // A "szabad" ertek ket forrasbol jon, es a NAGYOBB nyer.
        //
        // Azert nem eleg a `maxRange`: van driver, ami 0-t vagy ertelmetlen
        // szamot mond ra. Arra epitve a vedelem NEMAN semmit nem csinal - a
        // kapcsolo bekapcsolva all, az erzekelo be van kotve, esemenyek is
        // jonnek, es a kepernyo mégis reagal mindenre. A ténylegesen látott
        // legnagyobb mérés viszont mindig igaz: azt az erzekelo maga mondta.
        val far = maxOf(sane(maxRange), sane(farthestSeen))
        if (far <= 0f) return false

        return value < minOf(far, NEAR_CM)
    }

    private fun sane(value: Float): Float = if (value.isNaN() || value <= 0f) 0f else value

    /** A képernyő némítása. Kikapcsolt védelemnél SOHA nem tiltunk. */
    fun blocksTouch(enabled: Boolean, covered: Boolean): Boolean = enabled && covered

    /**
     * Az érzékelő megfigyelése — megtanulja, mekkora nála a „szabad" érték.
     *
     * Azért van állapota, mert a `Sensor.getMaximumRange()` nem megbízható, a
     * ténylegesen látott legnagyobb mérés viszont igen. Ha az app takart
     * érzékelővel indul, az első szabad mérésig nem tilt — inkább maradjon ki
     * egy tiltás, mint hogy a telefon indulás után halott képernyővel jöjjön.
     */
    class Watcher {

        private var farthest: Float = 0f

        /** A pillanatnyi állapot. Más szálról íródik, mint ahol olvassák. */
        @Volatile
        var covered: Boolean = false
            private set

        /** @return igaz, ha az állapot MEGVÁLTOZOTT ettől a méréstől */
        fun onReading(value: Float, maxRange: Float): Boolean {
            if (value.isNaN() || value < 0f) return false
            if (value > farthest) farthest = value
            val next = isCovered(value, maxRange, farthest)
            val changed = next != covered
            covered = next
            return changed
        }

        /** Leiratkozáskor: takarás nélküli állapot. A tanult érték megmarad. */
        fun release() {
            covered = false
        }
    }
}
