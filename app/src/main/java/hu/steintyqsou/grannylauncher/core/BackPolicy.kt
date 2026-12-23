package hu.steintyqsou.grannylauncher.core

/**
 * Mit tegyen a VISSZA gomb?
 *
 * A launcherben a vissza-gomb sosem léphet ki — de van, amikor annál is
 * kevesebbet szabad tennie: **hívás közben semmit**. A rendszer navigációs sávja
 * a hívás képernyője alatt is ott marad, és egy koppintás a kis nyílra a
 * kezdőlapra vitt: a nagyi elvesztette a fogadás gombot, vagy beszélgetés közben
 * eltűnt a bontás. A gomb ilyenkor nem visz sehova — ráadásul a képernyőről is
 * eltüntetjük, mert ami nem látszik, azt nem is nyomják meg véletlenül.
 */
object BackPolicy {

    enum class Action {
        /** Nem történik semmi — a vissza-gomb elnyelve. */
        NOTHING,

        /** A felül lévő átfedés (PIN) bezárása. */
        DISMISS_OVERLAY,

        /** Vissza a kezdőlapra. */
        GO_HOME,
    }

    /**
     * @param phase a hívás állapota
     * @param lockShowing igaz, ha a zárképernyő van kint
     * @param hasOverlay igaz, ha bármilyen átfedés van kint (PIN vagy zár)
     * @param onHome igaz, ha már a kezdőlapon állunk
     */
    fun decide(
        phase: CallPhase,
        lockShowing: Boolean,
        hasOverlay: Boolean,
        onHome: Boolean,
    ): Action = when {
        // Hívás alatt a vissza-gomb HALOTT. Ez a legfontosabb sor: enélkül a
        // rendszersáv nyila kidobja a hívásképernyőt.
        phase != CallPhase.IDLE -> Action.NOTHING
        // A zár pont az a kijárat, aminek nem szabad egy gombnyomásra nyílnia.
        lockShowing -> Action.NOTHING
        hasOverlay -> Action.DISMISS_OVERLAY
        onHome -> Action.NOTHING
        else -> Action.GO_HOME
    }

    /** Hívás alatt a rendszer navigációs sávja nem látszik. */
    fun hideNavigationBar(phase: CallPhase): Boolean = phase != CallPhase.IDLE
}
