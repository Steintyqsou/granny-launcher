package hu.steintyqsou.grannylauncher.core

/**
 * A nem fogadott hívás **tartozás**, és csak egyféleképpen múlik el: ha a
 * hívót SIKERESEN visszahívták.
 *
 * Korábban a napló megnyitása mindenkit egyszerre elintézettnek jelölt. Ez
 * hihetően nézett ki — „látta, tehát tudja" —, a valóságban viszont pont
 * fordítva működött: a nagyi megnyitotta a listát, hogy megnézze, ki kereste,
 * és ezzel eltüntette az összes emlékeztetőt. Aki nem lett visszahívva, arról
 * többé semmi nem szólt.
 *
 * A tárcsázás sem elég: kicsengett, senki nem vette fel — a tartozás megmarad.
 * Egy hívás akkor számít teljesítettnek, amikor a vonal tényleg létrejön.
 *
 * Hívónként külön: egy visszahívás EGY ember tartozását törli, a többiét nem.
 */
object MissedCallDebt {

    enum class Action {
        /** Marad minden úgy, ahogy volt. */
        KEEP,

        /** A visszahívott hívó tartozása rendezve. */
        SETTLE,

        /** A visszahívás nem jött létre — a tartozás megmarad, a jelölés elévül. */
        FORGET,
    }

    /**
     * @param phase a hívás állapota
     * @param hasPendingCallback igaz, ha épp egy visszahívás van folyamatban
     */
    fun onPhase(phase: CallPhase, hasPendingCallback: Boolean): Action = when {
        !hasPendingCallback -> Action.KEEP
        // A vonal letrejott: BESZELTEK. Ez az egyetlen dolog, ami rendezi.
        phase == CallPhase.ACTIVE -> Action.SETTLE
        // A hivas veget ert anelkul, hogy letrejott volna a vonal: kicsengett,
        // vagy a nagyi meggondolta magat. A tartozas marad.
        phase == CallPhase.IDLE -> Action.FORGET
        else -> Action.KEEP
    }

    /**
     * Töröl-e bármit a napló megnyitása?
     *
     * Nem. Azért van kimondva külön, hogy a teszt is kimondhassa: ez volt a
     * hiba, és nem szabad visszacsúsznia „kényelmi" okból.
     */
    const val OPENING_LOG_SETTLES = false

    /** Egy hívás a naplóból, a tartozás eldöntéséhez. */
    data class LogCall(val number: String, val timestamp: Long, val missed: Boolean, val talked: Boolean)

    /**
     * Melyik nem fogadott hívás tartozás még: amelyik UTÁN nem volt valódi
     * beszélgetés ugyanazzal a számmal. Beszélgetés = létrejött hívás (0 mp-nél
     * hosszabb), mindegy, ki hívott kit. A rendszer „látott” jelölése nem számít:
     * azt egy értesítés elhúzása is törli, a nagyi pedig még nem beszélt senkivel.
     *
     * @return a [calls] sorrendjében, hívásonként: tartozás-e
     */
    fun owed(calls: List<LogCall>): List<Boolean> = calls.map { m ->
        m.missed && calls.none {
            it.talked && it.timestamp > m.timestamp && PhoneNumbers.sameNumber(it.number, m.number)
        }
    }
}
