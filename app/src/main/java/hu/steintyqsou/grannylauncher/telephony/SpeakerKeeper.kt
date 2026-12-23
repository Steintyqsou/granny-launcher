package hu.steintyqsou.grannylauncher.telephony

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import hu.steintyqsou.grannylauncher.core.AutoSpeaker
import hu.steintyqsou.grannylauncher.core.CallPhase
import hu.steintyqsou.grannylauncher.data.LauncherPreferences

/**
 * A kihangosítás gondozója — a folyamat szintjén, nem a képernyőben.
 *
 * Korábban ez a logika a `MainActivity`-ben ült, és ez rossz hely volt: a rádiós
 * gombbal indított hívásnál pont az a helyzet, amikor lehet, hogy nincs
 * előtérben képernyő — a nyakban lógó jeladót akkor nyomják meg, amikor a
 * telefon az asztalon van. Ha a hangszóró kapcsolása a képernyőtől függ, a
 * hívás létrejön, és a másik fél hiába beszél.
 *
 * Két pillanatban kapcsol, és MINDKETTŐT ellenőrzi:
 *  - **kicsengéskor** azonnal (kimenő hívásnál a hívás kezdete a kicsengés),
 *  - **a vonal létrejötte után** [AutoSpeaker.DELAY_MS]-mal újra, mert a
 *    rendszer felépüléskor maga állítja be a hangútvonalat, és az addig
 *    bekapcsolt hangszórót visszateszi fülhallgatóra.
 *
 * Az egyszeri kérés kevés: a hangútvonal-váltást a keretrendszer kicsengés
 * közben gyakran eldobja — kivétel és naplósor nélkül. Ezért a TÉNYLEGES
 * állapotot kérdezzük vissza, és amíg nem áll be, ismétlünk.
 */
object SpeakerKeeper {

    /** Ennyiszer, ennyit várva próbálkozunk, amíg a hangszóró tényleg bekapcsol. */
    const val TRIES = 10
    const val RETRY_MS = 400L

    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var actions: ActionRouter? = null
    private var attached = false

    private var scheduled = false
    private var dialingStarted = false
    private var tries = 0

    /** Idempotens: a képernyő és a rádió-szolgáltatás is hívhatja. */
    @Synchronized
    fun attach(context: Context) {
        if (attached) return
        attached = true
        val app = context.applicationContext
        actions = ActionRouter(app)
        CallHub.addListener(listener)
    }

    private val listener: (CallHub.Snapshot) -> Unit = { snapshot ->
        // A hangutvonal allitasa fo szalat var; a hivasfigyelo barhonnan jöhet.
        handler.post { onPhase(snapshot.phase) }
    }

    private fun onPhase(phase: CallPhase) {
        if (phase == CallPhase.IDLE) {
            reset()
            return
        }

        if (AutoSpeaker.switchNowForDialing(phase, SpeakerRequest.pending, dialingStarted)) {
            dialingStarted = true
            tries = 0
            handler.post(ensureDuringDialing)
        }

        when (AutoSpeaker.decide(phase, SpeakerRequest.pending, scheduled)) {
            AutoSpeaker.Action.SCHEDULE -> {
                scheduled = true
                handler.postDelayed(afterConnect, AutoSpeaker.DELAY_MS)
            }
            AutoSpeaker.Action.CANCEL -> reset()
            AutoSpeaker.Action.NOTHING -> Unit
        }
    }

    /** Kicsengés alatt: kapcsolj, mérd meg, és ha nem állt be, próbáld újra. */
    private val ensureDuringDialing = object : Runnable {
        override fun run() {
            val router = actions ?: return
            if (!SpeakerRequest.pending) return
            if (CallHub.current.phase != CallPhase.DIALING) return
            if (router.isSpeakerphoneOn()) {
                Log.d(TAG, "kicsengés: hangszóró BE ($tries. próbára)")
                return
            }
            router.setSpeakerphone(true)
            tries++
            if (tries <= TRIES) {
                handler.postDelayed(this, RETRY_MS)
            } else {
                Log.w(TAG, "kicsengés: a hangszóró $tries próbából sem kapcsolt be")
            }
        }
    }

    /** A vonal létrejötte után: ugyanígy, mérve. */
    private val afterConnect = object : Runnable {
        override fun run() {
            scheduled = false
            SpeakerRequest.clear()
            val router = actions ?: return
            if (CallHub.current.phase == CallPhase.IDLE) return
            router.setSpeakerphone(true)
            Log.d(TAG, "vonal utáni kihangosítás: ${router.isSpeakerphoneOn()}")
        }
    }

    private fun reset() {
        handler.removeCallbacks(ensureDuringDialing)
        handler.removeCallbacks(afterConnect)
        scheduled = false
        dialingStarted = false
        tries = 0
        // A hivas veget ert: a fuggoben levo keres nem szolhat bele a
        // kovetkezo hivasba.
        SpeakerRequest.clear()
    }

    private const val TAG = "SpeakerKeeper"
}
