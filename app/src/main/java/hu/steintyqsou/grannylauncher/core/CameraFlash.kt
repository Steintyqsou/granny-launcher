package hu.steintyqsou.grannylauncher.core

/**
 * A kamera vakuja: egy gomb, ami körbejár — Automatikus → Ki → Be → Automatikus.
 *
 * Videónál nincs „villanás", csak folyamatos fény: ott a Be világít, az
 * Automatikus pedig KI marad — egy magától fel-le kapcsolgató lámpa felvétel
 * közben csak zavarna.
 */
enum class CameraFlash {
    AUTO,
    OFF,
    ON;

    fun next(): CameraFlash = values()[(ordinal + 1) % values().size]

    /** Videó közben ég-e a lámpa. */
    val torchForVideo: Boolean get() = this == ON
}
