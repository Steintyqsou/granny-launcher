package hu.steintyqsou.grannylauncher.core

/**
 * Melyik másik kezdőképernyőre lépjünk ki.
 *
 * A launcherből kilépni annyit tesz, hogy egy MÁSIK kezdőképernyőt indítunk el.
 * Két csapda van benne, és mindkettő némán rossz:
 *  - ha magunkat választanánk, semmi nem történne, és a felhasználó azt hinné,
 *    hogy a gomb rossz;
 *  - a rendszer választó-párbeszéde (`android`, `com.android.settings`) is
 *    kezdőképernyőként hirdeti magát, de az nem launcher.
 */
object HomePicker {

    /** Nem valódi kezdőképernyők, csak annak hirdetik magukat. */
    private val NOT_A_LAUNCHER = setOf(
        "android",
        "com.android.settings",
        "com.android.systemui",
    )

    /** Ha több is van, ezeket keressük először — ez a gyári launcher. */
    private val PREFERRED = listOf(
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher",
    )

    fun pick(candidates: List<String>, ownPackage: String): String? {
        val usable = candidates
            .filter { it.isNotBlank() && it != ownPackage && it !in NOT_A_LAUNCHER }
            .distinct()

        return PREFERRED.firstOrNull { it in usable } ?: usable.firstOrNull()
    }
}
