package hu.steintyqsou.grannylauncher.radio

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.alert.AlertCenter
import hu.steintyqsou.grannylauncher.alert.DeviceMonitor
import hu.steintyqsou.grannylauncher.core.RadioDispatcher
import hu.steintyqsou.grannylauncher.core.RadioMessage
import hu.steintyqsou.grannylauncher.core.RadioPacketParser
import hu.steintyqsou.grannylauncher.core.RadioPolicy
import hu.steintyqsou.grannylauncher.core.RemoteActionKind
import hu.steintyqsou.grannylauncher.core.RemoteBindings
import hu.steintyqsou.grannylauncher.core.alert.AlertEvent
import hu.steintyqsou.grannylauncher.core.alert.BridgeLink
import hu.steintyqsou.grannylauncher.data.LauncherPreferences
import hu.steintyqsou.grannylauncher.telephony.SpeakerKeeper
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * A rádiós híd figyelése: UDP porton várja a kódokat, és végrehajtja a hozzájuk
 * rendelt műveletet.
 *
 * Előtérszolgáltatás, mert a lényege pont az, hogy AKKOR is működjön, amikor a
 * képernyő sötét és a launcher megállt.
 *
 * ## Akkumulátor
 *
 * A híd minden kódot CÍMZETTEN is elküld annak a telefonnak, amelyik `PING`-gel
 * jelentkezett. A címzett csomag alvó telefont is felébreszt (a Wi-Fi chip
 * továbbítja), a szórt (broadcast) csomagot viszont alvó kijelzőnél a rendszer
 * eldobja. Ezért:
 *
 * - **nincs Wi-Fi „nagy teljesítményű” zár** — az kikapcsolta a Wi-Fi
 *   energiatakarékos módját, és ez volt a gyors merülés egyik fő oka;
 * - **multicast-zár csak akkor**, ha nincs megadva hídcím (ilyenkor csak a
 *   szórt csomagra számíthatunk) — különben a hálózat minden szórt csomagja
 *   felébresztené a telefont;
 * - a vétel blokkol, időtúllépés nélkül: nincs másodpercenkénti ébredés.
 *
 * Két üzemmód ([hu.steintyqsou.grannylauncher.core.LauncherSettings.radioPowerSaving]):
 *
 * - **Mindig éber** (alap): a processzort ébren tartjuk, a jelentkezés 20
 *   másodpercenként megy. A legmegbízhatóbb.
 * - **Takarékos**: a processzor elalhat; a jelentkezést a rendszer ébresztője
 *   indítja ([PING_INTERVAL_SAVING_MS]), mély alvásban ritkábban. A vett csomag
 *   ilyenkor is felébreszt, és a feldolgozás idejére rövid zárat tartunk.
 *
 * A kapcsolat élő jele a `pong` (a PING-re adott címzett válasz) — ebből jön a
 * „nincs jel a hídtól” / „visszatért” riasztás ([BridgeLink]).
 */
class RadioService : Service() {

    private var worker: Thread? = null
    private var pinger: Thread? = null
    private val pingSignal = Object()

    @Volatile
    private var running = false
    @Volatile
    private var powerSaving = false
    private var socket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val dispatcher = RadioDispatcher()
    private val link = BridgeLink()
    private val recentSeqs = hu.steintyqsou.grannylauncher.core.RecentSeqs()

    /** A gyári beállítás riasztása egyszer megy, amíg a híd azon marad. */
    @Volatile
    private var defaultsReported = false

    /** A beállított hídcím feloldott IP-je, és hogy MELYIK beállításból jött. */
    @Volatile
    private var resolved: Pair<String, InetAddress>? = null
    private val preferences by lazy { LauncherPreferences(applicationContext) }
    private val executor by lazy { RadioExecutor(applicationContext, preferences) }
    private val power by lazy { ContextCompat.getSystemService(this, PowerManager::class.java) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        // A kihangositas gondozoja a szolgaltatasbol is el: a radios gombot
        // akkor nyomjak meg, amikor a telefon nincs kezben.
        SpeakerKeeper.attach(this)
        DeviceMonitor.attach(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopListening()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PING -> {
                // A rendszer ebresztoje: takarekos modban innen megy a jelentkezes.
                if (running) pingInBackground(delayMs = 0)
                scheduleNextPing()
                return START_STICKY
            }
        }
        val settings = preferences.read()
        startListening(settings.radioPort, settings.radioPowerSaving)
        return START_STICKY
    }

    private fun startListening(port: Int, saving: Boolean) {
        ensureChannel()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            statusNotification(port),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            },
        )
        if (running && saving == powerSaving) return
        if (running) stopListening()
        running = true
        powerSaving = saving

        if (!saving) {
            // Mindig eber mod: a jelentkezo szal csak ebren levo processzoron fut.
            wakeLock = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, LOCK_TAG)?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Regi Androidon alvas kozben a Wi-Fi le is kapcsolhat; a sima
            // (nem nagy teljesitmenyu) zar ezt akadalyozza meg, az energiatakarekos
            // modot NEM kapcsolja ki. Android 10-tol hatastalan, nem kell.
            @Suppress("DEPRECATION")
            wifiLock = wifi?.createWifiLock(WifiManager.WIFI_MODE_FULL, LOCK_TAG)?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }
        if (preferences.read().radioAddress.isBlank() || RadioHub.learning) {
            // Cim nelkul nincs jelentkezes, csak a szort csomag johet.
            multicastLock = wifi?.createMulticastLock(LOCK_TAG)?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        worker = Thread({ listenLoop(port) }, "radio-udp").also { it.start() }
        if (saving) {
            pingInBackground(delayMs = FIRST_PING_DELAY_MS)
            scheduleNextPing()
        } else {
            pinger = Thread({ pingLoop() }, "radio-ping").also { it.start() }
        }
    }

    private fun listenLoop(port: Int) {
        val sock = try {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                // Idotullepes NINCS: a leallitas a socket bezarasaval hat, es
                // igy a szal nem ebred fel masodpercenkent feleslegesen.
                bind(InetSocketAddress(port))
            }
        } catch (e: Exception) {
            Log.w(TAG, "a $port port nem nyitható: ${e.message}")
            RadioHub.setStatus(RadioHub.Status.Failed(e.message ?: e.javaClass.simpleName))
            running = false
            stopSelf()
            return
        }
        socket = sock
        RadioHub.setStatus(RadioHub.Status.Listening(port))

        val buffer = ByteArray(1500)
        val packet = DatagramPacket(buffer, buffer.size)
        while (running) {
            try {
                packet.length = buffer.size
                sock.receive(packet)
            } catch (e: Exception) {
                if (running) Log.w(TAG, "vétel hiba: ${e.message}")
                break
            }
            val text = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
            val source = packet.address?.hostAddress.orEmpty()
            Log.d(TAG, "csomag $source-tol: ${text.take(80)}")
            // Takarekos modban a csomag ebresztette fel a telefont: a
            // feldolgozas (akar egy hivas inditasa) idejere ebren tartjuk.
            val hold = if (powerSaving) power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, LOCK_TAG + ":rx") else null
            hold?.acquire(HANDLE_WAKE_MS)
            try {
                handle(text, source)
            } finally {
                runCatching { if (hold?.isHeld == true) hold.release() }
            }
        }
        sock.close()
        RadioHub.setStatus(RadioHub.Status.Stopped)
    }

    /** Mindig éber mód: jelentkezés a hídnál [PING_INTERVAL_MS]-onként. */
    private fun pingLoop() {
        while (running) {
            pingOnce(waitForPong = false)
            synchronized(pingSignal) {
                if (running) runCatching { pingSignal.wait(PING_INTERVAL_MS) }
            }
        }
    }

    /**
     * Takarékos mód: a zárat MÉG ITT, a hívó szálon vesszük fel — a rendszer
     * ébresztője csak addig tartja ébren a telefont, amíg ez visszatér.
     */
    private fun pingInBackground(delayMs: Long) {
        val hold = power?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, LOCK_TAG + ":ping")
        hold?.acquire(PING_WAKE_MS)
        Thread({
            try {
                if (delayMs > 0) SystemClock.sleep(delayMs)
                pingOnce(waitForPong = true)
            } finally {
                runCatching { if (hold?.isHeld == true) hold.release() }
            }
        }, "radio-ping-1").start()
    }

    /**
     * Egy jelentkezés a hídnál. A híd a `PING`-re CÍMZETTEN válaszol (`pong`),
     * és megjegyzi a címünket: innentől minden kódot nekünk is elküld.
     *
     * A FIGYELŐ socketről megy, hogy a válasz a figyelt portra jöjjön vissza.
     */
    private fun pingOnce(waitForPong: Boolean) {
        val address = preferences.read().radioAddress.trim().ifEmpty { return }
        run {
            val target = target(address)
            val sock = socket
            if (target != null && sock != null) runCatching {
                val data = "PING".toByteArray()
                sock.send(DatagramPacket(data, data.size, target, preferences.read().radioPort))
            }.onFailure { Log.w(TAG, "a híd nem szólítható meg: ${it.message}") }
            link.onPingSent()?.let { alert(it) }
            // A pong-ra rovid ideig varunk ebren (takarekos mod): kulonben a
            // processzor elalhat, mielott a valasz feldolgozodik.
            if (waitForPong) SystemClock.sleep(PONG_WAIT_MS)
        }
    }

    /**
     * A híd címe. Névnél (`rfconnect.local`) a feloldás drága (mDNS-kérdés,
     * multicast), ezért csak akkor ismételjük, ha a híd egy ideje nem válaszol —
     * routeres hálózaton a címe ilyenkor változhatott.
     */
    private fun target(address: String): InetAddress? {
        val cached = resolved?.takeIf { it.first == address && link.state != BridgeLink.State.DOWN }
        if (cached != null) return cached.second
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val mdnsLock = wifi?.createMulticastLock(LOCK_TAG + ":mdns")?.apply { setReferenceCounted(false) }
        return try {
            mdnsLock?.acquire()
            BridgeAddress.resolve(address)?.also { resolved = address to it }
                ?: resolved?.takeIf { it.first == address }?.second
        } finally {
            runCatching { if (mdnsLock?.isHeld == true) mdnsLock.release() }
        }
    }

    private fun handle(text: String, source: String) {
        val expected = preferences.read().radioAddress.trim()
        // Megadott cim eseten CSAK onnan fogadunk el kodot. A port nyitva all
        // mindenkinek, aki ugyanazon a wifin van - egy idegen csomag kulonben
        // hivast inditana.
        if (expected.isNotEmpty() && source != expectedIp(expected)) return

        val message = RadioPacketParser.parse(text, System.currentTimeMillis(), source) ?: return
        // Barmilyen ervenyes csomag a hidtol: el a kapcsolat.
        RadioHub.onHeartbeat(System.currentTimeMillis())
        link.onReply()?.let { alert(it) }

        when (message) {
            is RadioMessage.Heartbeat -> onDefaults(message.defaults)
            is RadioMessage.Pong -> message.status?.let {
                RadioHub.onBridgeStatus(it)
                onDefaults(it.defaults)
            }
            else -> Unit
        }

        if (message is RadioMessage.Code) {
            val packet = message.packet
            if (packet.seq >= 0) {
                // Nyugta: a hid addig ujrakuldi. Az ismetelt sorszam mar nem cselekszik.
                sendAck(source, packet.seq)
                if (!recentSeqs.firstTime(source, packet.seq, packet.receivedAtMs)) return
            }
            Log.d(TAG, "kód: ${packet.code} (${packet.bits} bit, $source)")
            RadioHub.publish(packet)
            // Tanulo modban a kod NEM cselekszik: a beallitas-kepernyo
            // csak megmutatja, mit csinalna.
            if (RadioHub.learning) return
            if (!dispatcher.shouldAct(packet.code, packet.receivedAtMs)) return
            val binding = RemoteBindings.find(preferences.remoteBindings, packet.code) ?: return
            executor.run(binding.action)
            if (binding.action.kind == RemoteActionKind.SOS) {
                alert(AlertEvent.RADIO_SOS)
            } else {
                alert(AlertEvent.RADIO_BUTTON, binding.action.name.ifBlank { binding.action.kind.name })
            }
        }
    }

    private fun onDefaults(defaults: Boolean) {
        if (!preferences.read().bridgeEnabled) return RadioHub.setDefaults(false)
        RadioHub.setDefaults(defaults)
        if (defaults && !defaultsReported) {
            defaultsReported = true
            alert(AlertEvent.BRIDGE_DEFAULTS)
        } else if (!defaults) {
            defaultsReported = false
        }
    }

    private fun sendAck(source: String, seq: Long) {
        val sock = socket ?: return
        runCatching {
            val data = hu.steintyqsou.grannylauncher.core.BridgeProtocol.ack(seq).toByteArray()
            sock.send(DatagramPacket(data, data.size, InetAddress.getByName(source), preferences.read().radioPort))
        }.onFailure { Log.w(TAG, "nyugta nem ment: ${it.message}") }
    }

    private fun alert(event: AlertEvent, detail: String = "") =
        AlertCenter.report(applicationContext, event, detail = detail)

    /** A beállított cím IP-je: feloldva, ha már megvan; IP-címnél önmaga. */
    private fun expectedIp(expected: String): String =
        resolved?.takeIf { it.first == expected }?.second?.hostAddress ?: expected

    private fun scheduleNextPing() {
        if (!running || !powerSaving) return
        val alarms = ContextCompat.getSystemService(this, AlarmManager::class.java) ?: return
        // Pontatlan, de alvasban is lefuto ebreszto: pontos ebresztohoz kulon
        // engedely kellene, es mely alvasban a rendszer azt is ritkitja.
        alarms.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + PING_INTERVAL_SAVING_MS,
            pingIntent(),
        )
    }

    private fun pingIntent(): PendingIntent = PendingIntent.getService(
        this,
        0,
        Intent(this, RadioService::class.java).setAction(ACTION_PING),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun stopListening() {
        running = false
        synchronized(pingSignal) { pingSignal.notifyAll() }
        runCatching { socket?.close() }
        runCatching { multicastLock?.release() }
        runCatching { wifiLock?.release() }
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { ContextCompat.getSystemService(this, AlarmManager::class.java)?.cancel(pingIntent()) }
        socket = null
        multicastLock = null
        wifiLock = null
        wakeLock = null
        link.reset()
        RadioHub.setStatus(RadioHub.Status.Stopped)
    }

    override fun onDestroy() {
        stopListening()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = ContextCompat.getSystemService(this, NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.radio_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        manager.createNotificationChannel(channel)
    }

    private fun statusNotification(port: Int): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.radio_channel))
            .setContentText(getString(R.string.radio_listening, port))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    companion object {
        private const val TAG = "RadioService"
        private const val LOCK_TAG = "grannylauncher:radio"
        private const val CHANNEL_ID = "radio"
        private const val NOTIFICATION_ID = 4331
        private const val PING_INTERVAL_MS = 20_000L
        const val PING_INTERVAL_SAVING_MS = 60_000L
        private const val PING_WAKE_MS = 8_000L
        private const val FIRST_PING_DELAY_MS = 500L
        private const val PONG_WAIT_MS = 1_500L
        private const val HANDLE_WAKE_MS = 10_000L
        const val ACTION_STOP = "hu.steintyqsou.grannylauncher.RADIO_STOP"
        const val ACTION_PING = "hu.steintyqsou.grannylauncher.RADIO_PING"

        fun sync(context: Context) {
            val preferences = LauncherPreferences(context)
            val enabled = preferences.read().bridgeEnabled
            val kell = RadioPolicy.shouldListen(enabled, RadioHub.learning)
            // Kikapcsolt hidnal a gyari jelzes se maradjon fenn (kezdolap, riasztas).
            if (!enabled) RadioHub.setDefaults(false)
            val intent = Intent(context, RadioService::class.java)
            // A hattérbol inditott szolgaltatas API 26 ota kivetelt dobhat. Az
            // elmaradt leallitas nem er annyit, hogy osszeomoljon tole a
            // launcher - a kovetkezo inditas ugyis rendbe teszi.
            runCatching {
                if (kell) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent.setAction(ACTION_STOP))
                }
            }.onFailure { Log.w(TAG, "a rádió-figyelés nem állítható: ${it.message}") }
        }
    }
}
