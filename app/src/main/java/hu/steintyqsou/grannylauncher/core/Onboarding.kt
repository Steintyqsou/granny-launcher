package hu.steintyqsou.grannylauncher.core

/**
 * A telepítés utáni bevezető lépései.
 *
 * A gondozó végigmegy rajtuk, mielőtt odaadja a telefont. A kötelező
 * lépéseken nem lehet továbblépni, amíg nincsenek beállítva — enélkül a
 * launcher félkészen kerülne a nagyihoz (PIN nélkül nincs gondozói mód).
 *
 * A rendszer engedélyeit és szerepeit kérő lépések (kezdőképernyő, őrző…) NEM
 * kötelezők: van telefon, amelyen valamelyik nem adható meg, és akkor a
 * gondozó beragadt volna a bevezetőben. Később a Beállításokban pótolhatók.
 */
object Onboarding {

    enum class Step(val required: Boolean) {
        LANGUAGE(required = true),
        WELCOME(required = true),
        PIN(required = true),
        PERMISSIONS(required = false),
        HOME(required = false),
        DIALER(required = false),
        SMS(required = false),
        GUARD(required = false),
        BATTERY(required = false),
        SOS(required = false),
        /** Hogyan lehet kilepni: az ora nyomva tartasa + PIN. Csak elmagyaraz. */
        ADMIN_INFO(required = true),
        DONE(required = true),
    }

    val STEPS: List<Step> = Step.values().toList()

    /** Hányadik lépés (1-től), a „3 / 11" kiíráshoz. */
    fun position(step: Step): Int = step.ordinal + 1

    /** Továbbléphet-e: ha kész, vagy ha a lépés kihagyható. */
    fun canContinue(step: Step, done: Boolean): Boolean = done || !step.required

    fun next(step: Step): Step? = STEPS.getOrNull(step.ordinal + 1)

    fun previous(step: Step): Step? = STEPS.getOrNull(step.ordinal - 1)

    /** A mentett lépés visszaolvasva; ismeretlen vagy üres névre az első. */
    fun restore(saved: String): Step = STEPS.firstOrNull { it.name == saved } ?: Step.LANGUAGE
}
