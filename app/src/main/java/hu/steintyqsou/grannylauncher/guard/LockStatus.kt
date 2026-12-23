package hu.steintyqsou.grannylauncher.guard

import hu.steintyqsou.grannylauncher.core.GuardPolicy

/**
 * A zár állapota, egy helyen, a launcher és az őrző szolgáltatás között.
 *
 * `object`, mert a kettő ugyanabban a folyamatban fut, de egymástól függetlenül
 * indul: az őrzőt a rendszer indítja (akár a launcher előtt, újraindításkor),
 * a launchert a HOME gomb.
 */
object LockStatus {

    @Volatile
    var lockEnabled: Boolean = true
        private set

    @Volatile
    var adminMode: Boolean = false
        private set

    /**
     * Látszik-e a launcher. Ha a zár úgy kapcsol vissza, hogy közben egy másik
     * app van elöl (admin módban megnyitott Beállítások, és a képernyő
     * elaludt), az őrzőnek magától kell visszahoznia — új ablakesemény nem jön.
     */
    @Volatile
    var launcherVisible: Boolean = false

    val active: Boolean get() = GuardPolicy.active(lockEnabled, adminMode)

    /**
     * A gondozó fehérlistája (kezdőlap-csempék + külön engedélyezett appok).
     * A launcher tölti fel mentéskor, az őrző indulásakor maga olvassa be.
     */
    @Volatile
    var userAllowed: Set<String> = emptySet()
        private set

    fun setUserAllowed(packages: Set<String>) {
        if (userAllowed == packages) return
        userAllowed = packages
        notifyListeners()
    }

    private val listeners = mutableSetOf<() -> Unit>()

    fun setLockEnabled(enabled: Boolean) {
        if (lockEnabled == enabled) return
        lockEnabled = enabled
        notifyListeners()
    }

    fun setAdminMode(admin: Boolean) {
        if (adminMode == admin) return
        adminMode = admin
        notifyListeners()
    }

    @Synchronized
    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    @Synchronized
    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        val most = synchronized(this) { listeners.toList() }
        most.forEach { it() }
    }
}
