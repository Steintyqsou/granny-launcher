package hu.steintyqsou.grannylauncher.ui

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import hu.steintyqsou.grannylauncher.core.CallEntry
import hu.steintyqsou.grannylauncher.core.CallLogGrouping
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.core.Conversation
import hu.steintyqsou.grannylauncher.core.Conversations
import hu.steintyqsou.grannylauncher.core.CallPhase
import hu.steintyqsou.grannylauncher.core.MissedCallDebt
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.core.Message
import hu.steintyqsou.grannylauncher.core.MessageInbox
import hu.steintyqsou.grannylauncher.data.LauncherPreferences
import hu.steintyqsou.grannylauncher.sms.DefaultSms
import hu.steintyqsou.grannylauncher.sms.SmsStore
import hu.steintyqsou.grannylauncher.telephony.ContactWriter
import hu.steintyqsou.grannylauncher.telephony.PhoneRepository
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PhoneRepository(application)
    private val contactWriter = ContactWriter(application)
    private val preferences = LauncherPreferences(application)
    private val resolver = application.contentResolver
    private val handler = Handler(Looper.getMainLooper())

    /**
     * Élő frissítés: új SMS vagy új híváslista-bejegyzés azonnal átszámolja a
     * jelvényeket.
     *
     * Enélkül a kezdőlap csak akkor frissült, amikor a felhasználó ráváltott —
     * a nagyi a képernyőt nézve nem látta volna, hogy közben üzenete jött.
     */
    private val contentObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            // A szolgaltato egy uzenetre tobb ertesitest is kuld; egy rovid
            // varakozas osszevonja oket, kulonben minden SMS-re otszor
            // olvasnank vegig a teljes postafiokot.
            handler.removeCallbacks(refreshRunnable)
            handler.postDelayed(refreshRunnable, REFRESH_DEBOUNCE_MS)
        }
    }

    private val refreshRunnable = Runnable { refresh() }

    init {
        runCatching {
            resolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, contentObserver)
            resolver.registerContentObserver(Telephony.Mms.CONTENT_URI, true, contentObserver)
            resolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, contentObserver)
            // A Nevjegyek appban vagy a Google-fiokban vegzett valtozas is
            // latsszon azonnal, ne csak a kovetkezo kepernyovaltaskor.
            resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, contentObserver)
        }
    }

    override fun onCleared() {
        handler.removeCallbacks(refreshRunnable)
        runCatching { resolver.unregisterContentObserver(contentObserver) }
        super.onCleared()
    }

    private val _settings = MutableLiveData(preferences.read())
    val settings: LiveData<LauncherSettings> = _settings

    private val _contacts = MutableLiveData<List<Contact>>(emptyList())
    val contacts: LiveData<List<Contact>> = _contacts

    /** Kedvencek: a rendszerben csillagozott névjegyek. */
    private val _favorites = MutableLiveData<List<Contact>>(emptyList())
    val favorites: LiveData<List<Contact>> = _favorites

    private val _callLog = MutableLiveData<List<CallEntry>>(emptyList())
    val callLog: LiveData<List<CallEntry>> = _callLog

    /** Csak a beérkezett üzenetek — a lista és a jelvények ezen alapulnak. */
    private val _messages = MutableLiveData<List<Message>>(emptyList())
    val messages: LiveData<List<Message>> = _messages

    /** Beérkezett ÉS elküldött, egyben — a csevegésekhez. */
    private val _allMessages = MutableLiveData<List<Message>>(emptyList())
    val allMessages: LiveData<List<Message>> = _allMessages

    private val _unreadKeys = MutableLiveData<Set<String>>(emptySet())
    val unreadKeys: LiveData<Set<String>> = _unreadKeys

    private val _locallyRead = MutableLiveData(preferences.readMessageKeys)
    val locallyRead: LiveData<Set<String>> = _locallyRead

    val missedCount: Int get() = CallLogGrouping.missedCallerCount(_callLog.value.orEmpty())

    val unreadCount: Int
        get() = MessageInbox.unreadCount(
            _messages.value.orEmpty(),
            _unreadKeys.value.orEmpty(),
            _locallyRead.value.orEmpty(),
        )

    fun unreadMessages(): List<Message> = MessageInbox.unread(
        _messages.value.orEmpty(),
        _unreadKeys.value.orEmpty(),
        _locallyRead.value.orEmpty(),
    )

    fun isUnread(message: Message): Boolean = MessageInbox.isUnread(
        message,
        _unreadKeys.value.orEmpty(),
        _locallyRead.value.orEmpty(),
    )

    fun markRead(message: Message) {
        // A peldauzenet nem kerul a mentett olvasottak koze.
        if (demoMode) return
        preferences.markMessageRead(message.key)
        _locallyRead.value = preferences.readMessageKeys
        // Alapertelmezett SMS-appkent a rendszerbe is beirjuk: igy mas
        // uzenetkuldo (ha valaha visszavaltanak) sem mutatja ujkent.
        val app = getApplication<Application>()
        if (message.uri.isNotBlank() && DefaultSms.isDefault(app)) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { SmsStore.markRead(app, message.uri) }
        }
    }

    /**
     * Bemutató mód: a listákban a példaadatok látszanak, nem a telefonéi.
     * Közben a rendszer értesítései (új SMS, híváslista) sem írhatják felül —
     * különben a bemutató közepén üres képernyő maradna.
     */
    var demoMode: Boolean = false
        set(value) {
            field = value
            refresh()
        }

    private fun showDemo() {
        val demo = hu.steintyqsou.grannylauncher.core.DemoData.build(
            preferences.appLanguage(), System.currentTimeMillis(), java.util.TimeZone.getDefault(),
        )
        _contacts.value = demo.contacts
        _favorites.value = demo.favorites
        _callLog.value = demo.callLog
        _messages.value = demo.inbox
        _allMessages.value = demo.inbox + demo.sent
        _unreadKeys.value = demo.unreadKeys
        _locallyRead.value = emptySet()
    }

    fun refresh() {
        if (demoMode) {
            _settings.value = preferences.read()
            showDemo()
            return
        }
        viewModelScope.launch {
            _settings.value = preferences.read()
            _contacts.value = repository.contacts()
            _favorites.value = repository.favorites()
            _callLog.value = repository.callLog()
            val beerkezett = repository.inbox()
            _messages.value = beerkezett
            _allMessages.value = beerkezett + repository.sent()
            _unreadKeys.value = repository.unreadKeys()
            _locallyRead.value = preferences.readMessageKeys
        }
    }

    /**
     * A hívó száma. Ha a rendszer nem adta meg (ezen a készüléken a számot vivő
     * broadcast aláírás-szintű engedélyt kér), a híváslista legfrissebb, pár
     * percen belüli bejegyzéséből pótoljuk.
     */
    fun resolveCallerNumber(fromSystem: String): String {
        if (fromSystem.isNotBlank()) return fromSystem
        val now = System.currentTimeMillis()
        return _callLog.value.orEmpty()
            .firstOrNull { now - it.timestamp in 0..RECENT_CALL_WINDOW_MS }
            ?.number
            .orEmpty()
    }

    /**
     * A nem fogadott hívások megjelölése látottként — ettől tűnik el a piros
     * jelvény. Szám nélkül az összeset jelöli.
     */
    /** A csevegések listája, a legutóbbi üzenet szerint rendezve. */
    fun conversations(): List<Conversation> =
        Conversations.build(_allMessages.value.orEmpty()) { isUnread(it) }

    fun conversationMessages(key: String): List<Message> =
        Conversations.messagesOf(_allMessages.value.orEmpty(), key)

    fun markMissedSeen(number: String? = null) {
        viewModelScope.launch {
            repository.markMissedSeen(number)
            refresh()
        }
    }

    /**
     * Kinek a visszahívása van folyamatban.
     *
     * A nem fogadott hívás tartozás, és csak SIKERES visszahívás rendezi — a
     * tárcsázás önmagában nem. Ezért itt megjegyezzük, kit hívtunk, és csak
     * akkor jelöljük elintézettnek, ha a vonal tényleg létrejött.
     */
    private var pendingCallback: String? = null

    fun noteCallback(number: String) {
        pendingCallback = number.takeIf { it.isNotBlank() }
    }

    /** A hívás állapotának változása — a [MissedCallDebt] dönt. */
    fun onCallPhase(phase: CallPhase) {
        when (MissedCallDebt.onPhase(phase, pendingCallback != null)) {
            MissedCallDebt.Action.SETTLE -> {
                pendingCallback?.let { markMissedSeen(it) }
                pendingCallback = null
            }
            MissedCallDebt.Action.FORGET -> pendingCallback = null
            MissedCallDebt.Action.KEEP -> Unit
        }
    }

    /**
     * Hol tartott a telefon képernyő, amikor a névjegykezelő megnyílt. A kezelő
     * rendes képernyő, tehát a telefonét leváltja; visszatérve ugyanott kell
     * folytatni, nem a kedvenceknél.
     */
    var phoneReturnState: Pair<String, String?>? = null

    /** A galériából megosztott kép: az Üzenetek ezzel nyílik meg, üres címzettel. */
    var pendingShare: MediaItem? = null

    /** Névjegy mentése; a végén `done(sikerült)` a fő szálon. */
    fun saveContact(
        id: Long,
        originalNumber: String,
        name: String,
        number: String,
        starred: Boolean,
        done: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            val ok = contactWriter.save(id, originalNumber, name, number, starred)
            refresh()
            done(ok)
        }
    }

    fun deleteContact(contact: Contact, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = contactWriter.delete(contact.id)
            refresh()
            done(ok)
        }
    }

    fun setStarred(contact: Contact, starred: Boolean, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = contactWriter.setStarred(contact.id, starred)
            refresh()
            done(ok)
        }
    }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        val updated = transform(_settings.value ?: LauncherSettings())
        preferences.write(updated)
        _settings.value = updated
    }

    private companion object {
        /** Ennél régebbi naplóbejegyzés már nem a mostani hívás. */
        const val RECENT_CALL_WINDOW_MS = 3 * 60 * 1000L

        /** Ennyit várunk, mielőtt egy értesítés-sorozatra újraolvasunk. */
        const val REFRESH_DEBOUNCE_MS = 400L
    }
}
