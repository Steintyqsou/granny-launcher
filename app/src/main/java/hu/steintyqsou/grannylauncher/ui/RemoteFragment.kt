package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.PhoneNumbers
import hu.steintyqsou.grannylauncher.core.RemoteAction
import hu.steintyqsou.grannylauncher.core.RemoteActionKind
import hu.steintyqsou.grannylauncher.core.RemoteBinding
import hu.steintyqsou.grannylauncher.core.RadioProbe
import hu.steintyqsou.grannylauncher.core.RemoteBindings
import hu.steintyqsou.grannylauncher.databinding.FragmentRemoteBinding
import hu.steintyqsou.grannylauncher.guard.AppAccess
import hu.steintyqsou.grannylauncher.radio.BatteryOptimization
import hu.steintyqsou.grannylauncher.radio.RadioHub
import hu.steintyqsou.grannylauncher.radio.RadioService

/**
 * Rádiós gomb: a távirányító gombjaihoz művelet rendelése.
 *
 * A menete az, ahogy egy távirányítót meg lehet tanítani: **nyomd meg a
 * gombot**, és a képernyő megmondja, mi van vele. Ha még nincs hozzárendelve
 * semmi, lehet választani. Ha van, kiírja, mit csinálna:
 *
 * - **Módosít**: a feladat részletei szerkeszthetők (üzenetnél a szöveg és a
 *   címzettek, hívásnál a szám, appnál az app), alul a **Törlés**;
 * - **Más feladat**: új szerep a gombnak — a régi teljesen lecserélődik.
 *
 * Minden módosítás azonnal mentődik, amint a feladat teljes.
 *
 * Ez az EGYETLEN hely, ahol a vett kód **nem hajtja végre** a műveletet.
 */
class RemoteFragment : Fragment(), MainActivity.Refreshable {

    private var _binding: FragmentRemoteBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private lateinit var arrows: ScrollArrows

    /** Melyik lépésnél tartunk. */
    private enum class Step { SHOW, PICK_ACTION, EDIT, PICK_NUMBER, PICK_APP, PICK_CHAT }

    /** Mire kell a számválasztó: a gyorshívó számára, vagy új SMS-címzettnek. */
    private enum class NumberFor { DIAL, SMS }

    private var step = Step.SHOW
    private var code: Long? = null

    /** A szerkesztett feladat. Mentve van, amint teljes. */
    private var draft: RemoteAction? = null
    private var numberFor = NumberFor.DIAL

    /** A választó a szerkesztőből nyílt: utána oda térünk vissza. */
    private var editing = false

    /** A telepített appok (az „Alkalmazás megnyitása” választójához; `null`, amíg töltődik). */
    private var apps: List<AppAccess.InstalledApp>? = null

    private val codeListener: (hu.steintyqsou.grannylauncher.core.RadioPacket) -> Unit = { packet ->
        activity?.runOnUiThread {
            if (_binding == null) return@runOnUiThread
            // Egy uj gombnyomas mindig ELOLROL kezdi: kozben valtott a
            // felhasznalo tavirányítót, es a felig kesz muvelet mar mashoz
            // tartozna.
            code = packet.code
            step = Step.SHOW
            draft = null
            render()
        }
    }

    private val statusListener: (RadioHub.Status) -> Unit = { status ->
        activity?.runOnUiThread {
            if (_binding != null) renderStatus(status)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentRemoteBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.title.screenTitle.setText(R.string.radio_title)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        arrows = ScrollArrows(
            binding.arrows.scrollUp,
            binding.arrows.scrollDown,
            binding.arrows.root,
        )
        arrows.bindTo(binding.scroller, viewModel.settings.value?.fingerScrollEnabled ?: true)
        binding.back.root.onPress(host.pressMode) { host.goBack(Screen.REMOTE.backTarget()) }

        setFragmentResultListener(REQ_NUMBER) { _, bundle ->
            val number = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            if (PhoneNumbers.isDialable(number)) {
                onNumberPicked(number, nameFor(number) ?: number)
            } else {
                toast(R.string.messages_bad_number)
            }
        }
        setFragmentResultListener(REQ_SMS_TEXT) { _, bundle ->
            val text = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            if (text.isEmpty()) return@setFragmentResultListener
            update { it.copy(text = text) }
        }
        setFragmentResultListener(REQ_CHAT) { _, bundle ->
            val chat = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            if (chat.isEmpty()) return@setFragmentResultListener
            if (!TELEGRAM_CHAT_ID.matches(chat)) return@setFragmentResultListener toast(R.string.alerts_bad_value)
            addChat(chat)
        }

        // A szonda masodpercenkent frissul: ebbol latszik adb nelkul is, hogy
        // lecsukott kijelzo utan megjott-e barmi a hidtol.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    renderProbe()
                    delay(1_000)
                }
            }
        }

        code = RadioHub.lastPacket?.code
        render()
    }

    override fun onStart() {
        super.onStart()
        // Tanulo mod: a vett kod itt NEM hajtodik vegre. A figyelest is itt
        // inditjuk, kulonben egy meg ures listanal nem szolna a szolgaltatas,
        // es soha nem lehetne az elso gombot betanitani.
        RadioHub.learning = true
        RadioHub.addListener(codeListener)
        RadioHub.addStatusListener(statusListener)
        RadioService.sync(requireContext())
    }

    override fun onStop() {
        RadioHub.learning = false
        RadioHub.removeListener(codeListener)
        RadioHub.removeStatusListener(statusListener)
        // A figyeles akkor marad, ha van mit figyelni: legalabb egy gomb.
        RadioService.sync(requireContext())
        super.onStop()
    }

    override fun refresh() = render()

    private fun renderProbe() {
        if (_binding == null) return
        val now = System.currentTimeMillis()
        val heartbeat = RadioProbe.ageMs(RadioHub.lastHeartbeatMs, now)
        val base = when {
            heartbeat == null -> getString(R.string.radio_probe_never)
            RadioProbe.isAlive(RadioHub.lastHeartbeatMs, now) ->
                getString(R.string.radio_probe_alive, heartbeat / 1000)
            else -> getString(R.string.radio_probe_dead, heartbeat / 1000)
        }
        val codeAge = RadioProbe.ageMs(RadioHub.lastCodeMs, now)
        binding.radioProbe.text =
            if (codeAge == null) base
            else base + " " + getString(R.string.radio_probe_code, codeAge / 1000)
    }

    private fun renderStatus(status: RadioHub.Status) {
        binding.radioStatus.text = when (status) {
            is RadioHub.Status.Listening -> getString(R.string.radio_status_listening, status.port)
            is RadioHub.Status.Failed -> getString(R.string.radio_status_failed, status.reason)
            RadioHub.Status.Stopped -> getString(R.string.radio_status_stopped)
        }
    }

    private fun existing(): RemoteBinding? =
        code?.let { RemoteBindings.find(host.preferences.remoteBindings, it) }

    private fun render() {
        if (_binding == null) return
        renderStatus(RadioHub.status)
        val current = code
        binding.radioCode.text =
            if (current == null) getString(R.string.radio_waiting)
            else getString(R.string.radio_code, current)

        val saved = existing()
        binding.radioHint.text = when {
            current == null -> getString(R.string.radio_press)
            step == Step.PICK_NUMBER && numberFor == NumberFor.SMS -> getString(R.string.radio_pick_sms)
            step == Step.PICK_NUMBER -> getString(R.string.radio_pick_number)
            step == Step.PICK_APP -> getString(R.string.radio_pick_app)
            step == Step.PICK_CHAT -> getString(R.string.radio_pick_chat)
            step == Step.EDIT -> getString(R.string.radio_edit_hint)
            step == Step.PICK_ACTION -> getString(if (saved != null) R.string.radio_replace_hint else R.string.radio_free)
            saved != null -> getString(R.string.radio_not_executed)
            else -> getString(R.string.radio_free)
        }

        val rows = when {
            current == null -> listOf(dozeRow())
            step == Step.PICK_NUMBER -> numberRows()
            step == Step.PICK_APP -> appRows()
            step == Step.PICK_CHAT -> chatRows()
            step == Step.EDIT -> editRows()
            step == Step.PICK_ACTION -> actionRows()
            saved != null -> assignedRows(saved) + dozeRow()
            else -> actionRows()
        }
        binding.items.bindSettings(rows, host.pressMode)
        arrows.refresh()
    }

    /** A már hozzárendelt gomb: mit csinálna, és mit lehet vele tenni. */
    private fun assignedRows(binding: RemoteBinding): List<SettingRow> = listOf(
        SettingRow.Action(
            title = describe(binding.action),
            subtitle = getString(R.string.radio_taken),
            onClick = { },
        ),
        SettingRow.Navigate(
            title = getString(R.string.radio_modify),
            subtitle = getString(R.string.radio_modify_hint),
            onClick = { startEdit(binding.action) },
        ),
        SettingRow.Navigate(
            title = getString(R.string.radio_other_task),
            subtitle = getString(R.string.radio_other_task_hint),
            onClick = { step = Step.PICK_ACTION; render() },
        ),
        SettingRow.Action(
            title = getString(R.string.radio_delete),
            danger = true,
            onClick = { delete(binding.code) },
        ),
    )

    /**
     * Az akkumulátor-korlátozás állapota — a TÉNYLEGES, nem a remélt. Mély
     * alvásban a rendszer a nem mentesített appok hálózatát felfüggeszti: a híd
     * küld, és a csomag meg sem érkezik. Ez a sor kimondja, ha ez a helyzet.
     */
    private fun dozeRow(): SettingRow {
        val mentes = BatteryOptimization.isExempt(requireContext())
        return SettingRow.Navigate(
            title = getString(R.string.radio_doze),
            subtitle = getString(if (mentes) R.string.radio_doze_exempt else R.string.radio_doze_limited),
            onClick = {
                if (mentes) return@Navigate
                val elindult = runCatching {
                    startActivity(BatteryOptimization.requestIntent(requireContext()))
                    true
                }.getOrDefault(false)
                if (!elindult) toast(R.string.radio_doze_failed)
            },
        )
    }

    private fun startEdit(action: RemoteAction) {
        draft = action
        editing = true
        step = Step.EDIT
        render()
    }

    // ------------------------------------------------------------ szerkesztés

    private fun editRows(): List<SettingRow> {
        val d = draft ?: return emptyList()
        val rows = mutableListOf<SettingRow>()
        rows += SettingRow.Navigate(
            title = getString(R.string.radio_task, kindLabel(d.kind)),
            subtitle = getString(R.string.radio_other_task_hint),
            onClick = { step = Step.PICK_ACTION; render() },
        )
        when (d.kind) {
            RemoteActionKind.SPEED_DIAL -> rows += SettingRow.Navigate(
                title = getString(R.string.radio_calls, d.name.ifBlank { d.number }),
                subtitle = getString(R.string.radio_tap_to_change),
                onClick = { numberFor = NumberFor.DIAL; step = Step.PICK_NUMBER; render() },
            )
            RemoteActionKind.OPEN_APP -> rows += SettingRow.Navigate(
                title = getString(R.string.radio_action_open_app_of, d.name.ifBlank { d.packageName }),
                subtitle = getString(R.string.radio_tap_to_change),
                onClick = { step = Step.PICK_APP; loadApps(); render() },
            )
            RemoteActionKind.SMS -> rows += messageRows(d)
            RemoteActionKind.SOS, RemoteActionKind.ANSWER, RemoteActionKind.HANGUP -> Unit
        }
        rows += SettingRow.Action(
            title = getString(R.string.radio_done),
            subtitle = missing(d) ?: "",
            onClick = ::finishEdit,
        )
        existing()?.let { saved ->
            rows += SettingRow.Action(
                title = getString(R.string.radio_delete),
                subtitle = getString(R.string.radio_delete_hint),
                danger = true,
                onClick = { delete(saved.code) },
            )
        }
        return rows
    }

    /** Üzenet: szöveg, SMS-címzettek, Telegram chatek, MQTT. Egy címzettre koppintva eltávolítható. */
    private fun messageRows(d: RemoteAction): List<SettingRow> {
        val rows = mutableListOf<SettingRow>()
        rows += SettingRow.Navigate(
            title = getString(R.string.radio_message_text),
            subtitle = d.text.ifBlank { getString(R.string.radio_message_text_none) },
            onClick = {
                host.showTextInput(
                    requestKey = REQ_SMS_TEXT,
                    title = getString(R.string.radio_sms_text),
                    initial = d.text,
                    layout = Keyboard.Layout.LETTERS,
                    maxLength = Keyboard.MAX_MESSAGE,
                )
            },
        )
        for (number in d.numbers) {
            rows += SettingRow.Action(
                title = getString(R.string.radio_recipient_sms, nameFor(number) ?: number),
                subtitle = getString(R.string.radio_recipient_remove, number),
                onClick = { update { it.copy(numbers = it.numbers - number) } },
            )
        }
        rows += SettingRow.Navigate(
            title = getString(R.string.radio_add_sms),
            subtitle = "",
            onClick = { numberFor = NumberFor.SMS; step = Step.PICK_NUMBER; render() },
        )
        for (chat in d.telegramChats) {
            rows += SettingRow.Action(
                title = getString(R.string.radio_recipient_telegram, chatName(chat) ?: chat),
                subtitle = getString(R.string.radio_recipient_remove, chat),
                onClick = { update { it.copy(telegramChats = it.telegramChats - chat) } },
            )
        }
        val alerts = host.preferences.alertConfig
        rows += SettingRow.Navigate(
            title = getString(R.string.radio_add_telegram),
            subtitle = if (alerts.telegram.usable) "" else getString(R.string.radio_telegram_needs_token),
            onClick = { step = Step.PICK_CHAT; render() },
        )
        rows += SettingRow.Toggle(
            title = getString(R.string.radio_mqtt),
            subtitle = getString(if (alerts.mqtt.usable) R.string.radio_mqtt_hint else R.string.radio_mqtt_needs_setup),
            on = d.mqtt,
            onToggle = { update { it.copy(mqtt = !it.mqtt) } },
        )
        return rows
    }

    /** Mi hiányzik még, hogy a feladat menthető legyen (`null`, ha semmi). */
    private fun missing(d: RemoteAction): String? = when {
        d.isComplete -> null
        d.kind == RemoteActionKind.SMS && d.text.isBlank() && !d.hasRecipients -> getString(R.string.radio_missing_both)
        d.kind == RemoteActionKind.SMS && d.text.isBlank() -> getString(R.string.radio_missing_text)
        d.kind == RemoteActionKind.SMS -> getString(R.string.radio_missing_recipient)
        else -> getString(R.string.radio_missing_recipient)
    }

    private fun finishEdit() {
        val d = draft ?: return
        missing(d)?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show(); return }
        step = Step.SHOW
        draft = null
        render()
    }

    /** A vázlat módosítása; ha teljes, azonnal mentjük. */
    private fun update(change: (RemoteAction) -> RemoteAction) {
        val d = draft ?: return
        val next = change(d)
        draft = next
        step = Step.EDIT
        if (next.isComplete) store(next)
        render()
    }

    private fun addChat(chat: String) {
        update { if (chat in it.telegramChats) it else it.copy(telegramChats = it.telegramChats + chat) }
    }

    // ------------------------------------------------------------ választók

    private fun actionRows(): List<SettingRow> = listOf(
        RemoteActionKind.SPEED_DIAL,
        RemoteActionKind.SOS,
        RemoteActionKind.SMS,
        RemoteActionKind.ANSWER,
        RemoteActionKind.HANGUP,
        RemoteActionKind.OPEN_APP,
    ).map { kind ->
        SettingRow.Navigate(
            title = kindLabel(kind),
            subtitle = "",
            onClick = { onKindPicked(kind) },
        )
    }

    /** Új szerep a gombnak: a régi feladat TELJESEN lecserélődik. */
    private fun onKindPicked(kind: RemoteActionKind) {
        editing = false
        when (kind) {
            RemoteActionKind.SPEED_DIAL -> {
                draft = RemoteAction(kind)
                numberFor = NumberFor.DIAL
                step = Step.PICK_NUMBER
                render()
            }
            RemoteActionKind.OPEN_APP -> {
                draft = RemoteAction(kind)
                step = Step.PICK_APP
                loadApps()
                render()
            }
            // Az uzenetnek tobb resze van: a szerkeszto jon, ures vazlattal.
            RemoteActionKind.SMS -> startEdit(RemoteAction(kind))
            // Ezek onmagukban teljesek: nincs mit megkerdezni.
            RemoteActionKind.SOS, RemoteActionKind.ANSWER, RemoteActionKind.HANGUP -> save(RemoteAction(kind))
        }
    }

    /** Kit hívjon / kinek üzenjen: a névjegyek, plusz a kézi számbeírás. */
    private fun numberRows(): List<SettingRow> {
        val rows = mutableListOf<SettingRow>()
        rows += SettingRow.Navigate(
            title = getString(R.string.messages_manual_number),
            subtitle = "",
            onClick = {
                host.showTextInput(
                    requestKey = REQ_NUMBER,
                    title = getString(R.string.messages_manual_number),
                    initial = "",
                    layout = Keyboard.Layout.PHONE,
                    maxLength = Keyboard.MAX_PHONE,
                )
            },
        )
        if (editing) {
            rows += SettingRow.Navigate(getString(R.string.radio_back_to_edit), "", onClick = { step = Step.EDIT; render() })
        }
        for (contact in viewModel.contacts.value.orEmpty()) {
            rows += SettingRow.Navigate(
                title = contact.name,
                subtitle = contact.number,
                onClick = { onNumberPicked(contact.number, contact.name) },
            )
        }
        return rows
    }

    private fun onNumberPicked(number: String, name: String) {
        when (numberFor) {
            NumberFor.SMS -> update { if (number in it.numbers) it else it.copy(numbers = it.numbers + number) }
            NumberFor.DIAL -> {
                val next = RemoteAction(RemoteActionKind.SPEED_DIAL, number = number, name = name)
                // Szerkesztesbol jottunk: vissza oda; uj feladatnal kesz.
                if (editing) update { next } else save(next)
            }
        }
    }

    /** Telegram chat: a gondozók chatjei gyors választásnak, plusz kézi beírás. */
    private fun chatRows(): List<SettingRow> {
        val rows = mutableListOf<SettingRow>()
        for (cg in host.preferences.alertConfig.caregivers) {
            for (chat in cg.telegramChatIds) {
                rows += SettingRow.Navigate(
                    title = cg.name.ifBlank { chat },
                    subtitle = chat,
                    onClick = { addChat(chat) },
                )
            }
        }
        rows += SettingRow.Navigate(
            title = getString(R.string.alerts_chat_manual),
            subtitle = getString(R.string.radio_chat_manual_hint),
            onClick = {
                host.showTextInput(
                    requestKey = REQ_CHAT,
                    title = getString(R.string.alerts_caregiver_chat),
                    initial = "",
                    layout = Keyboard.Layout.SIGNS,
                    maxLength = 33,
                    systemKeyboard = true,
                )
            },
        )
        rows += SettingRow.Navigate(
            title = getString(R.string.radio_back_to_edit),
            subtitle = "",
            onClick = { step = Step.EDIT; render() },
        )
        return rows
    }

    private fun loadApps() {
        if (apps != null) return
        val ctx = requireContext().applicationContext
        viewLifecycleOwner.lifecycleScope.launch {
            apps = withContext(Dispatchers.IO) { AppAccess.installedApps(ctx) }
            if (_binding != null && step == Step.PICK_APP) render()
        }
    }

    /** Melyik appot nyissa meg: a telepített appok (a tiltottak, pl. a Beállítások, nélkül). */
    private fun appRows(): List<SettingRow> {
        val list = apps ?: return listOf(SettingRow.Action(getString(R.string.radio_apps_loading)) {})
        if (list.isEmpty()) return listOf(SettingRow.Action(getString(R.string.apps_none)) {})
        return list.map { app ->
            SettingRow.Navigate(
                title = app.label,
                subtitle = "",
                onClick = {
                    save(
                        RemoteAction(
                            RemoteActionKind.OPEN_APP,
                            name = app.label,
                            packageName = app.packageName,
                            activityName = app.activityName,
                        )
                    )
                },
            )
        }
    }

    // ------------------------------------------------------------ mentés

    /** Mentés jelzés nélkül (szerkesztés közben minden lépés menthet). */
    private fun store(action: RemoteAction) {
        val current = code ?: return
        if (!action.isComplete) return
        host.preferences.remoteBindings =
            RemoteBindings.upsert(host.preferences.remoteBindings, RemoteBinding(current, action))
        // Betanitott gomb csak bekapcsolt hiddal mukodik: kapcsoljuk be.
        if (viewModel.settings.value?.bridgeEnabled != true) viewModel.updateSettings { it.copy(bridgeEnabled = true) }
        // A gomb appja engedelyezett: az orzo kulonben visszadobna.
        AppAccess.reload(requireContext())
        RadioService.sync(requireContext())
    }

    private fun save(action: RemoteAction) {
        if (!action.isComplete) return
        store(action)
        step = Step.SHOW
        draft = null
        toast(R.string.radio_saved)
        render()
    }

    private fun delete(target: Long) {
        host.preferences.remoteBindings =
            RemoteBindings.remove(host.preferences.remoteBindings, target)
        AppAccess.reload(requireContext())
        RadioService.sync(requireContext())
        step = Step.SHOW
        draft = null
        toast(R.string.radio_deleted)
        render()
    }

    // ------------------------------------------------------------ feliratok

    private fun kindLabel(kind: RemoteActionKind): String = getString(
        when (kind) {
            RemoteActionKind.SPEED_DIAL -> R.string.radio_action_speed_dial
            RemoteActionKind.SOS -> R.string.radio_action_sos
            RemoteActionKind.SMS -> R.string.radio_action_sms
            RemoteActionKind.ANSWER -> R.string.radio_action_answer
            RemoteActionKind.HANGUP -> R.string.radio_action_hangup
            RemoteActionKind.OPEN_APP -> R.string.radio_action_open_app
        }
    )

    private fun describe(action: RemoteAction): String = when (action.kind) {
        RemoteActionKind.SPEED_DIAL -> getString(
            R.string.radio_action_speed_dial_of,
            action.name.ifBlank { action.number },
        )
        RemoteActionKind.SMS -> getString(R.string.radio_action_sms_of, recipientsSummary(action))
        RemoteActionKind.SOS -> getString(R.string.radio_action_sos)
        RemoteActionKind.ANSWER -> getString(R.string.radio_action_answer)
        RemoteActionKind.HANGUP -> getString(R.string.radio_action_hangup)
        RemoteActionKind.OPEN_APP -> getString(R.string.radio_action_open_app_of, action.name.ifBlank { action.packageName })
    }

    private fun recipientsSummary(action: RemoteAction): String = buildList {
        action.numbers.forEach { add(nameFor(it) ?: it) }
        action.telegramChats.forEach { add("Telegram: " + (chatName(it) ?: it)) }
        if (action.mqtt) add("MQTT")
    }.joinToString(", ")

    private fun nameFor(number: String): String? = viewModel.contacts.value
        ?.firstOrNull { PhoneNumbers.sameNumber(it.number, number) }
        ?.name

    /** A chat gazdája a gondozók közül, ha ismert. */
    private fun chatName(chat: String): String? = host.preferences.alertConfig.caregivers
        .firstOrNull { chat in it.telegramChatIds }?.name?.ifBlank { null }

    private fun toast(text: Int) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val REQ_NUMBER = "radio_number"
        const val REQ_SMS_TEXT = "radio_sms_text"
        const val REQ_CHAT = "radio_chat"

        /** Chat ID: szám, csoportnál negatív; vagy `@csatornanev`. */
        val TELEGRAM_CHAT_ID = Regex("""-?\d{1,20}|@[A-Za-z0-9_]{5,32}""")
    }
}
