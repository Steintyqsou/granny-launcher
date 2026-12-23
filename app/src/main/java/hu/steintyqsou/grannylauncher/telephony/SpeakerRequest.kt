package hu.steintyqsou.grannylauncher.telephony

/**
 * Kérés arra, hogy a következő létrejövő hívás kihangosítva szóljon.
 *
 * Azért folyamat-szintű és nem az Activity mezője, mert a kérés a rádiós
 * gombtól is jöhet: azt a háttérben futó szolgáltatás veszi, amikor a képernyő
 * még sötét, és Activity esetleg nincs is. Az időzítést (a vonal létrejötte
 * UTÁN kapcsolunk) ugyanaz a kód végzi, mint eddig — lásd
 * [hu.steintyqsou.grannylauncher.core.AutoSpeaker].
 */
object SpeakerRequest {

    @Volatile
    var pending: Boolean = false
        private set

    fun request() {
        pending = true
    }

    fun clear() {
        pending = false
    }
}
