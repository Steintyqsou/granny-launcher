package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.lifecycleScope
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.alert.AlertCenter
import hu.steintyqsou.grannylauncher.alert.TelegramSender
import hu.steintyqsou.grannylauncher.core.AppLanguage
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.alert.AlertConfig
import hu.steintyqsou.grannylauncher.core.alert.AlertEvent
import hu.steintyqsou.grannylauncher.core.alert.AlertNotice
import hu.steintyqsou.grannylauncher.core.alert.AlertText
import hu.steintyqsou.grannylauncher.core.alert.Caregiver
import hu.steintyqsou.grannylauncher.core.alert.MqttConfig
import hu.steintyqsou.grannylauncher.core.alert.TelegramParse
import hu.steintyqsou.grannylauncher.databinding.FragmentSettingsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Riasztások beállítása (csak admin módban). Minden témának saját menüpontja
 * van:
 *
 * ```
 * Riasztások
 *  ├ Riasztások küldése (be/ki)
 *  ├ Gondozók ── egy gondozó: név, SMS-szám, Telegram chat ID-k, kézbesítés
 *  ├ Események ── csoportok ── események
 *  ├ Telegram ── bot token, ellenőrzés
 *  ├ MQTT ── bróker, port, TLS, felhasználó, jelszó, téma
 *  ├ Üzenet formája ── kompakt, telefon neve, akku-küszöbök
 *  └ Próbaüzenet
 * ```
 *
 * Minden gondozó MINDEN bekapcsolt riasztást megkap. A technikai mezők
 * (token, bróker, jelszó, chat ID) a telefon billentyűzetét kérik.
 */
class AlertSettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var arrows: ScrollArrows

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private val section: Screen
        get() = Screen.valueOf(requireArguments().getString(ARG_SECTION) ?: Screen.SETTINGS_ALERTS.name)

    private val english get() = host.preferences.appLanguage() == AppLanguage.EN

    private var config: AlertConfig
        get() = host.preferences.alertConfig
        set(value) {
            host.preferences.alertConfig = value
            render()
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)
        arrows.bindTo(binding.scroller, viewModel.settings.value?.fingerScrollEnabled ?: true)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        binding.back.root.onPress(host.pressMode) { host.goBack(section.backTarget()) }

        for (key in TEXT_KEYS) {
            setFragmentResultListener(key) { k, bundle ->
                onText(k, bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim())
            }
        }
        if (section == Screen.SETTINGS_TELEGRAM_CHATS) findChats()
        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val b = _binding ?: return
        b.title.screenTitle.text = when (section) {
            Screen.SETTINGS_CAREGIVERS -> getString(R.string.alerts_caregivers)
            Screen.SETTINGS_CAREGIVER -> editing()?.name?.ifBlank { null } ?: getString(R.string.alerts_caregiver)
            Screen.SETTINGS_ALERT_EVENTS -> getString(R.string.alerts_events)
            Screen.SETTINGS_ALERT_GROUP -> AlertText.groupTitle(group, english)
            Screen.SETTINGS_TELEGRAM -> getString(R.string.alerts_telegram)
            Screen.SETTINGS_TELEGRAM_CHATS -> getString(R.string.alerts_telegram_find)
            Screen.SETTINGS_MQTT -> getString(R.string.alerts_mqtt)
            Screen.SETTINGS_ALERT_FORMAT -> getString(R.string.alerts_format)
            else -> getString(R.string.alerts_title)
        }
        val rows = when (section) {
            Screen.SETTINGS_CAREGIVERS -> caregiverListRows()
            Screen.SETTINGS_CAREGIVER -> caregiverRows()
            Screen.SETTINGS_ALERT_EVENTS -> groupRows()
            Screen.SETTINGS_ALERT_GROUP -> eventRows()
            Screen.SETTINGS_TELEGRAM -> telegramRows()
            Screen.SETTINGS_TELEGRAM_CHATS -> foundChatRows()
            Screen.SETTINGS_MQTT -> mqttRows()
            Screen.SETTINGS_ALERT_FORMAT -> formatRows()
            else -> mainRows()
        }
        b.items.bindSettings(rows, host.pressMode)
    }

    // ------------------------------------------------------------ főoldal

    private fun mainRows(): List<SettingRow> {
        val c = config
        val last = AlertCenter.lastResult
        return listOf(
            SettingRow.Toggle(
                title = getString(R.string.alerts_enabled),
                subtitle = getString(if (c.hasRecipients) R.string.alerts_enabled_hint else R.string.alerts_no_recipient),
                on = c.enabled,
                onToggle = { config = config.copy(enabled = !config.enabled) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_caregivers),
                subtitle = c.caregivers.joinToString(", ") { it.name.ifBlank { getString(R.string.alerts_caregiver_unnamed) } }
                    .ifEmpty { getString(R.string.alerts_caregivers_none) },
                onClick = { host.show(Screen.SETTINGS_CAREGIVERS) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_events),
                subtitle = getString(R.string.alerts_events_count, c.events.size, AlertEvent.values().size),
                onClick = { host.show(Screen.SETTINGS_ALERT_EVENTS) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_telegram),
                subtitle = getString(if (c.telegram.usable) R.string.alerts_ready else R.string.alerts_not_set),
                onClick = { host.show(Screen.SETTINGS_TELEGRAM) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_mqtt),
                subtitle = if (c.mqtt.usable) "${c.mqtt.host}:${c.mqtt.port}" else getString(R.string.alerts_off),
                onClick = { host.show(Screen.SETTINGS_MQTT) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_format),
                subtitle = preview(c.compact),
                onClick = { host.show(Screen.SETTINGS_ALERT_FORMAT) },
            ),
            SettingRow.Action(
                title = getString(R.string.alerts_test),
                subtitle = if (last == null) getString(R.string.alerts_test_hint)
                           else getString(R.string.alerts_last, AlertText.title(last.event, english), last.sent, last.total),
                onClick = ::sendTest,
            ),
        )
    }

    private fun sendTest() {
        if (!config.hasRecipients) {
            Toast.makeText(requireContext(), R.string.alerts_no_recipient, Toast.LENGTH_LONG).show()
            return
        }
        AlertCenter.report(requireContext(), AlertEvent.TEST)
        Toast.makeText(requireContext(), R.string.alerts_test_sent, Toast.LENGTH_LONG).show()
        binding.root.postDelayed({ render() }, 8_000)
    }

    private fun preview(compact: Boolean): String = AlertText.format(
        AlertNotice(AlertEvent.BATTERY_LOW, System.currentTimeMillis(), percent = 18),
        compact = compact,
        english = english,
        deviceName = config.deviceName,
    )

    // ------------------------------------------------------------ gondozók

    private fun caregiverListRows(): List<SettingRow> = buildList {
        for (cg in config.caregivers) {
            add(
                SettingRow.Navigate(
                    title = cg.name.ifBlank { getString(R.string.alerts_caregiver_unnamed) },
                    subtitle = caregiverSummary(cg),
                    onClick = {
                        editingId = cg.id
                        host.show(Screen.SETTINGS_CAREGIVER)
                    },
                )
            )
        }
        add(
            SettingRow.Action(
                title = getString(R.string.alerts_caregiver_add),
                onClick = {
                    val id = AlertConfig.newCaregiverId(config.caregivers)
                    config = config.copy(caregivers = config.caregivers + Caregiver(id = id, name = ""))
                    editingId = id
                    askText(REQ_CG_NAME, R.string.alerts_caregiver_name, "", Keyboard.Layout.LETTERS, Keyboard.MAX_NAME)
                },
            )
        )
    }

    private fun caregiverSummary(cg: Caregiver): String {
        if (!cg.enabled) return getString(R.string.alerts_caregiver_off)
        val parts = buildList {
            if (cg.telegramChatIds.isNotEmpty() && cg.delivery != Caregiver.Delivery.SMS_ONLY) {
                add("Telegram ×${cg.telegramChatIds.size}")
            }
            if (cg.phone.isNotBlank()) add("SMS ${cg.phone}")
        }
        return parts.joinToString(" · ").ifEmpty { getString(R.string.alerts_caregiver_incomplete) }
    }

    private fun editing(): Caregiver? = config.caregivers.firstOrNull { it.id == editingId }

    private fun updateEditing(change: (Caregiver) -> Caregiver) {
        val id = editingId ?: return
        config = config.copy(caregivers = config.caregivers.map { if (it.id == id) change(it) else it })
    }

    private fun caregiverRows(): List<SettingRow> {
        val cg = editing() ?: return emptyList()
        return buildList {
            add(
                SettingRow.Navigate(
                    title = getString(R.string.alerts_caregiver_name),
                    subtitle = cg.name.ifBlank { getString(R.string.alerts_caregiver_unnamed) },
                    onClick = { askText(REQ_CG_NAME, R.string.alerts_caregiver_name, cg.name, Keyboard.Layout.LETTERS, Keyboard.MAX_NAME) },
                )
            )
            add(
                SettingRow.Toggle(
                    title = getString(R.string.alerts_caregiver_enabled),
                    subtitle = getString(R.string.alerts_caregiver_enabled_hint),
                    on = cg.enabled,
                    onToggle = { updateEditing { it.copy(enabled = !it.enabled) } },
                )
            )
            add(
                SettingRow.Navigate(
                    title = getString(R.string.alerts_caregiver_phone),
                    subtitle = cg.phone.ifBlank { getString(R.string.alerts_optional) },
                    onClick = { askText(REQ_CG_PHONE, R.string.alerts_caregiver_phone, cg.phone, Keyboard.Layout.PHONE, Keyboard.MAX_PHONE) },
                )
            )
            for (chat in cg.telegramChatIds) {
                add(
                    SettingRow.Action(
                        title = getString(R.string.alerts_chat_entry, chat),
                        subtitle = getString(R.string.alerts_chat_remove_hint),
                        onClick = { updateEditing { it.copy(telegramChatIds = it.telegramChatIds - chat) } },
                    )
                )
            }
            add(
                SettingRow.Navigate(
                    title = getString(R.string.alerts_chat_find),
                    subtitle = getString(
                        if (config.telegram.usable) R.string.alerts_chat_find_hint else R.string.alerts_chat_need_token
                    ),
                    onClick = {
                        if (config.telegram.usable) host.show(Screen.SETTINGS_TELEGRAM_CHATS)
                        else host.show(Screen.SETTINGS_TELEGRAM)
                    },
                )
            )
            add(
                SettingRow.Navigate(
                    title = getString(R.string.alerts_chat_manual),
                    subtitle = getString(R.string.alerts_optional),
                    onClick = { askText(REQ_CG_CHAT, R.string.alerts_caregiver_chat, "", Keyboard.Layout.SIGNS, 32, system = true) },
                )
            )
            for (mode in Caregiver.Delivery.values()) {
                add(
                    SettingRow.Toggle(
                        title = getString(
                            when (mode) {
                                Caregiver.Delivery.AUTO -> R.string.alerts_delivery_auto
                                Caregiver.Delivery.SMS_ONLY -> R.string.alerts_delivery_sms
                                Caregiver.Delivery.ALL -> R.string.alerts_delivery_all
                            }
                        ),
                        subtitle = getString(
                            when (mode) {
                                Caregiver.Delivery.AUTO -> R.string.alerts_delivery_auto_hint
                                Caregiver.Delivery.SMS_ONLY -> R.string.alerts_delivery_sms_hint
                                Caregiver.Delivery.ALL -> R.string.alerts_delivery_all_hint
                            }
                        ),
                        on = cg.delivery == mode,
                        onToggle = { updateEditing { it.copy(delivery = mode) } },
                    )
                )
            }
            add(
                SettingRow.Action(
                    title = getString(R.string.alerts_caregiver_delete),
                    danger = true,
                    onClick = {
                        val id = cg.id
                        config = config.copy(caregivers = config.caregivers.filterNot { it.id == id })
                        editingId = null
                        host.show(Screen.SETTINGS_CAREGIVERS)
                    },
                )
            )
        }
    }

    // ------------------------------------------------------------ események

    private fun groupRows(): List<SettingRow> = AlertEvent.Group.values().mapNotNull { g ->
        val events = AlertEvent.values().filter { it.group == g && it != AlertEvent.TEST }
        if (events.isEmpty()) return@mapNotNull null
        val on = events.count { it in config.events }
        SettingRow.Navigate(
            title = AlertText.groupTitle(g, english),
            subtitle = getString(R.string.alerts_events_count, on, events.size),
            onClick = {
                group = g
                host.show(Screen.SETTINGS_ALERT_GROUP)
            },
        )
    }

    private fun eventRows(): List<SettingRow> =
        AlertEvent.values().filter { it.group == group && it != AlertEvent.TEST }.map { event ->
            val hint = buildString {
                append(getString(R.string.alerts_code, event.code(english)))
                if (event.needsBridgeFirmware) append(" · ").append(getString(R.string.alerts_needs_firmware))
            }
            SettingRow.Toggle(
                title = AlertText.title(event, english),
                subtitle = hint,
                on = event in config.events,
                onToggle = {
                    val now = config.events
                    config = config.copy(events = if (event in now) now - event else now + event)
                },
            )
        }

    // ------------------------------------------------------------ Telegram

    private fun telegramRows(): List<SettingRow> {
        val c = config
        return listOf(
            SettingRow.Navigate(
                title = getString(R.string.alerts_telegram_token),
                subtitle = if (c.telegram.usable) mask(c.telegram.botToken) else getString(R.string.alerts_telegram_token_hint),
                onClick = { askText(REQ_TG_TOKEN, R.string.alerts_telegram_token, c.telegram.botToken, Keyboard.Layout.SIGNS, 100, system = true) },
            ),
            SettingRow.Action(
                title = getString(R.string.alerts_telegram_check),
                subtitle = botName?.let { getString(R.string.alerts_telegram_bot, it) }
                    ?: getString(R.string.alerts_telegram_check_hint),
                onClick = ::checkBot,
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_telegram_howto),
                subtitle = getString(R.string.alerts_telegram_howto_hint),
                onClick = {},
            ),
        )
    }

    private fun checkBot() {
        val token = config.telegram.botToken
        if (token.isBlank()) return
        viewLifecycleOwner.lifecycleScope.launch {
            val json = withContext(Dispatchers.IO) { TelegramSender.getMe(token) }
            val name = json?.let(TelegramParse::botName)
            botName = name
            Toast.makeText(
                requireContext(),
                if (name != null) getString(R.string.alerts_telegram_bot, name)
                else getString(if (json == null) R.string.alerts_no_network else R.string.alerts_telegram_bad_token),
                Toast.LENGTH_LONG,
            ).show()
            render()
        }
    }

    private fun findChats() {
        val token = config.telegram.botToken
        found = null
        if (token.isBlank()) return
        viewLifecycleOwner.lifecycleScope.launch {
            val json = withContext(Dispatchers.IO) { TelegramSender.getUpdates(token) }
            found = json?.let(TelegramParse::chats) ?: emptyList()
            if (json == null) Toast.makeText(requireContext(), R.string.alerts_no_network, Toast.LENGTH_LONG).show()
            render()
        }
    }

    private fun foundChatRows(): List<SettingRow> = buildList {
        val list = found
        val have = editing()?.telegramChatIds.orEmpty()
        when {
            list == null -> add(SettingRow.Navigate(getString(R.string.alerts_loading), "", onClick = {}))
            list.isEmpty() -> add(
                SettingRow.Navigate(getString(R.string.alerts_chat_none), getString(R.string.alerts_chat_none_hint), onClick = {})
            )
            else -> list.forEach { chat ->
                add(
                    SettingRow.Toggle(
                        title = chat.label,
                        subtitle = chat.id,
                        on = chat.id in have,
                        onToggle = {
                            updateEditing {
                                it.copy(
                                    telegramChatIds = if (chat.id in it.telegramChatIds) it.telegramChatIds - chat.id
                                                      else it.telegramChatIds + chat.id
                                )
                            }
                        },
                    )
                )
            }
        }
        add(SettingRow.Action(title = getString(R.string.alerts_refresh), onClick = { findChats(); render() }))
    }

    // ------------------------------------------------------------ MQTT

    private fun mqttRows(): List<SettingRow> = buildList {
        val c = config
        add(
            SettingRow.Toggle(
                title = getString(R.string.alerts_mqtt_enabled),
                subtitle = getString(R.string.alerts_mqtt_hint),
                on = c.mqtt.enabled,
                onToggle = { config = config.copy(mqtt = config.mqtt.copy(enabled = !config.mqtt.enabled)) },
            )
        )
        if (!c.mqtt.enabled) return@buildList
        add(
            SettingRow.Navigate(
                title = getString(R.string.alerts_mqtt_host),
                subtitle = c.mqtt.host.ifBlank { getString(R.string.alerts_not_set) },
                onClick = { askText(REQ_MQTT_HOST, R.string.alerts_mqtt_host, c.mqtt.host, Keyboard.Layout.SIGNS, 100, system = true) },
            )
        )
        add(
            SettingRow.Navigate(
                title = getString(R.string.alerts_mqtt_port),
                subtitle = c.mqtt.port.toString(),
                onClick = { askText(REQ_MQTT_PORT, R.string.alerts_mqtt_port, c.mqtt.port.toString(), Keyboard.Layout.SIGNS, 5) },
            )
        )
        add(
            SettingRow.Toggle(
                title = getString(R.string.alerts_mqtt_tls),
                subtitle = getString(R.string.alerts_mqtt_tls_hint),
                on = c.mqtt.tls,
                onToggle = {
                    val m = config.mqtt
                    val tls = !m.tls
                    // A szokasos port atvaltasa, ha a felhasznalo meg nem irta at.
                    val port = when {
                        tls && m.port == MqttConfig.DEFAULT_PORT -> MqttConfig.DEFAULT_TLS_PORT
                        !tls && m.port == MqttConfig.DEFAULT_TLS_PORT -> MqttConfig.DEFAULT_PORT
                        else -> m.port
                    }
                    config = config.copy(mqtt = m.copy(tls = tls, port = port))
                },
            )
        )
        add(
            SettingRow.Navigate(
                title = getString(R.string.alerts_mqtt_user),
                subtitle = c.mqtt.username.ifBlank { getString(R.string.alerts_optional) },
                onClick = { askText(REQ_MQTT_USER, R.string.alerts_mqtt_user, c.mqtt.username, Keyboard.Layout.SIGNS, 64, system = true) },
            )
        )
        add(
            SettingRow.Navigate(
                title = getString(R.string.alerts_mqtt_pass),
                subtitle = if (c.mqtt.password.isBlank()) getString(R.string.alerts_optional) else "••••••",
                onClick = { askText(REQ_MQTT_PASS, R.string.alerts_mqtt_pass, "", Keyboard.Layout.SIGNS, 64, system = true) },
            )
        )
        add(
            SettingRow.Navigate(
                title = getString(R.string.alerts_mqtt_topic),
                subtitle = c.mqtt.topic,
                onClick = { askText(REQ_MQTT_TOPIC, R.string.alerts_mqtt_topic, c.mqtt.topic, Keyboard.Layout.SIGNS, 100, system = true) },
            )
        )
        add(
            SettingRow.Toggle(
                title = getString(R.string.alerts_mqtt_retain),
                subtitle = getString(R.string.alerts_mqtt_retain_hint),
                on = c.mqtt.retain,
                onToggle = { config = config.copy(mqtt = config.mqtt.copy(retain = !config.mqtt.retain)) },
            )
        )
    }

    // ------------------------------------------------------------ formátum

    private fun formatRows(): List<SettingRow> {
        val c = config
        return listOf(
            SettingRow.Toggle(
                title = getString(R.string.alerts_compact),
                subtitle = getString(R.string.alerts_compact_hint, preview(compact = true), preview(compact = false)),
                on = c.compact,
                onToggle = { config = config.copy(compact = !config.compact) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_device_name),
                subtitle = c.deviceName.ifBlank { getString(R.string.alerts_device_name_none) },
                onClick = { askText(REQ_DEVICE, R.string.alerts_device_name, c.deviceName, Keyboard.Layout.LETTERS, 20) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_battery_low),
                subtitle = "${c.lowPercent}%",
                onClick = { askText(REQ_LOW, R.string.alerts_battery_low, c.lowPercent.toString(), Keyboard.Layout.SIGNS, 2) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_battery_critical),
                subtitle = "${c.criticalPercent}%",
                onClick = { askText(REQ_CRITICAL, R.string.alerts_battery_critical, c.criticalPercent.toString(), Keyboard.Layout.SIGNS, 2) },
            ),
        )
    }

    private fun mask(secret: String): String =
        if (secret.length <= 6) "••••" else secret.take(4) + "…" + secret.takeLast(2)

    // ------------------------------------------------------------ szövegbevitel

    private fun askText(key: String, title: Int, initial: String, layout: Keyboard.Layout, max: Int, system: Boolean = false) {
        host.showTextInput(
            requestKey = key,
            title = getString(title),
            initial = initial,
            layout = layout,
            maxLength = max,
            systemKeyboard = system,
        )
    }

    private fun onText(key: String, text: String) {
        when (key) {
            REQ_DEVICE -> config = config.copy(deviceName = text)
            REQ_LOW -> {
                val low = text.toIntOrNull()?.takeIf { it in 5..90 } ?: return bad()
                config = config.copy(lowPercent = low, criticalPercent = config.criticalPercent.coerceAtMost(low))
            }
            REQ_CRITICAL -> {
                val critical = text.toIntOrNull()?.takeIf { it in 1..config.lowPercent } ?: return bad()
                config = config.copy(criticalPercent = critical)
            }
            REQ_CG_NAME -> {
                updateEditing { it.copy(name = text) }
                if (section == Screen.SETTINGS_CAREGIVERS) host.show(Screen.SETTINGS_CAREGIVER)
            }
            REQ_CG_PHONE -> updateEditing { it.copy(phone = text) }
            REQ_CG_CHAT -> if (text.isNotBlank()) {
                if (!TELEGRAM_CHAT_ID.matches(text)) return bad()
                updateEditing { if (text in it.telegramChatIds) it else it.copy(telegramChatIds = it.telegramChatIds + text) }
            }
            REQ_TG_TOKEN -> {
                botName = null
                config = config.copy(telegram = config.telegram.copy(botToken = text))
            }
            REQ_MQTT_HOST -> config = config.copy(mqtt = config.mqtt.copy(host = text))
            REQ_MQTT_PORT -> {
                val port = text.toIntOrNull()?.takeIf { it in 1..65535 } ?: return bad()
                config = config.copy(mqtt = config.mqtt.copy(port = port))
            }
            REQ_MQTT_USER -> config = config.copy(mqtt = config.mqtt.copy(username = text))
            REQ_MQTT_PASS -> config = config.copy(mqtt = config.mqtt.copy(password = text))
            REQ_MQTT_TOPIC -> if (text.isNotBlank()) config = config.copy(mqtt = config.mqtt.copy(topic = text))
        }
    }

    private fun bad() {
        Toast.makeText(requireContext(), R.string.alerts_bad_value, Toast.LENGTH_LONG).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_SECTION = "szakasz"

        /** Chat ID: szám, csoportnál negatív; vagy `@csatornanev`. */
        private val TELEGRAM_CHAT_ID = Regex("""-?\d{1,20}|@[A-Za-z0-9_]{5,32}""")

        // Folyamat-szintu allapot: a kepernyo-valtas uj fragmentet hoz.
        @Volatile
        private var editingId: String? = null

        @Volatile
        private var group: AlertEvent.Group = AlertEvent.Group.BATTERY

        @Volatile
        private var botName: String? = null

        @Volatile
        private var found: List<TelegramParse.Chat>? = null

        fun newInstance(section: Screen) = AlertSettingsFragment().apply {
            arguments = bundleOf(ARG_SECTION to section.name)
        }

        private const val REQ_DEVICE = "alert_device"
        private const val REQ_LOW = "alert_low"
        private const val REQ_CRITICAL = "alert_critical"
        private const val REQ_CG_NAME = "alert_cg_name"
        private const val REQ_CG_PHONE = "alert_cg_phone"
        private const val REQ_CG_CHAT = "alert_cg_chat"
        private const val REQ_TG_TOKEN = "alert_tg_token"
        private const val REQ_MQTT_HOST = "alert_mqtt_host"
        private const val REQ_MQTT_PORT = "alert_mqtt_port"
        private const val REQ_MQTT_USER = "alert_mqtt_user"
        private const val REQ_MQTT_PASS = "alert_mqtt_pass"
        private const val REQ_MQTT_TOPIC = "alert_mqtt_topic"

        private val TEXT_KEYS = listOf(
            REQ_DEVICE, REQ_LOW, REQ_CRITICAL, REQ_CG_NAME, REQ_CG_PHONE, REQ_CG_CHAT,
            REQ_TG_TOKEN, REQ_MQTT_HOST, REQ_MQTT_PORT, REQ_MQTT_USER, REQ_MQTT_PASS, REQ_MQTT_TOPIC,
        )
    }
}
