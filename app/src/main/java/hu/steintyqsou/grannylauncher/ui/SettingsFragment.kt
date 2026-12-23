package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import hu.steintyqsou.grannylauncher.core.LockState
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.KeyboardChoice
import hu.steintyqsou.grannylauncher.core.OutgoingCallDelay
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.core.PermissionWalk
import hu.steintyqsou.grannylauncher.radio.BatteryOptimization
import hu.steintyqsou.grannylauncher.sms.DefaultSms
import hu.steintyqsou.grannylauncher.telephony.DefaultDialer
import hu.steintyqsou.grannylauncher.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var arrows: ScrollArrows

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        arrows = ScrollArrows(
            binding.arrows.scrollUp,
            binding.arrows.scrollDown,
            binding.arrows.root,
        )
        arrows.bindTo(binding.scroller, viewModel.settings.value?.fingerScrollEnabled ?: true)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        // Almenubol a fooldalra, a fooldalrol a kezdolapra.
        binding.back.root.onPress(host.pressMode) { host.goBack(section.backTarget()) }
        viewModel.settings.observe(viewLifecycleOwner) { render(it) }

        // A sajat billentyuzet eredmenye ide er vissza. Azert figyelo es nem
        // visszahivas, mert a bevitel kozben a kepernyo ujraepulhet - a lambda
        // ilyenkor elveszne, es a beirt szam nyomtalanul eltunne.
        setFragmentResultListener(REQ_SOS_NUMBER) { _, bundle ->
            val number = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            viewModel.updateSettings { it.copy(sosNumber = number) }
            askSosName()
        }
        setFragmentResultListener(REQ_DELAY) { _, bundle ->
            val seconds = OutgoingCallDelay.parseSeconds(
                bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty()
            )
            if (seconds == null) {
                // Ertelmetlen ertek NEM kerul mentesre: kulonben a beallitas
                // ugy nezne ki, mintha megjegyezte volna, es kozben az
                // alapertelmezettel hivna.
                android.widget.Toast.makeText(
                    requireContext(),
                    R.string.settings_outgoing_delay_bad,
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            } else {
                viewModel.updateSettings { it.copy(outgoingDelaySeconds = seconds) }
            }
        }
        setFragmentResultListener(REQ_SOS_NAME) { _, bundle ->
            val name = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            viewModel.updateSettings {
                it.copy(sosName = name.ifEmpty { LauncherSettings.DEFAULT_SOS_NAME })
            }
        }
    }

    /** Melyik oldal ez: a főoldal, vagy a Hívás / Kezelés / Rádiós gombok almenü. */
    private val section: Screen
        get() = Screen.valueOf(requireArguments().getString(ARG_SECTION) ?: Screen.SETTINGS.name)

    private fun render(settings: LauncherSettings) {
        binding.title.screenTitle.setText(
            when (section) {
                Screen.SETTINGS_CALL -> R.string.settings_group_call
                Screen.SETTINGS_HANDLING -> R.string.settings_group_handling
                Screen.SETTINGS_RADIO -> R.string.settings_group_radio
                else -> R.string.settings_title
            }
        )
        val rows = when (section) {
            Screen.SETTINGS_CALL -> callRows(settings)
            Screen.SETTINGS_HANDLING -> handlingRows(settings)
            Screen.SETTINGS_RADIO -> radioRows(settings)
            else -> mainRows()
        }
        binding.items.bindSettings(rows, host.pressMode)
    }

    /** Főoldal: három almenü, és a két sor, ami nem fér egyik alá sem. */
    private fun mainRows(): List<SettingRow> {
        val missing = missingSteps()
        val alapHome = host.lock.isDefaultHome()
        return listOf(
            SettingRow.Navigate(
                title = getString(R.string.settings_group_call),
                subtitle = getString(R.string.settings_group_call_hint),
                onClick = { host.show(Screen.SETTINGS_CALL) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.settings_permissions),
                subtitle = if (missing.isEmpty()) getString(R.string.settings_permissions_ok)
                           else getString(
                               R.string.settings_permissions_missing,
                               missing.joinToString(", ") { stepName(it) },
                           ),
                onClick = ::startPermissionWalk,
            ),
            SettingRow.Navigate(
                title = getString(R.string.settings_group_handling),
                subtitle = getString(R.string.settings_group_handling_hint),
                onClick = { host.show(Screen.SETTINGS_HANDLING) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.settings_group_radio),
                subtitle = getString(R.string.settings_group_radio_hint),
                onClick = { host.show(Screen.SETTINGS_RADIO) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.alerts_title),
                subtitle = getString(R.string.alerts_group_hint),
                onClick = { host.show(Screen.SETTINGS_ALERTS) },
            ),
            SettingRow.Toggle(
                title = getString(R.string.settings_default_home),
                subtitle = getString(
                    if (alapHome) R.string.settings_default_home_on else R.string.settings_default_home_off
                ),
                on = alapHome,
                onToggle = { openSystemSetting { host.lock.openHomeSettings() } },
            ),
            SettingRow.Navigate(
                title = getString(R.string.tour_start),
                subtitle = getString(R.string.tour_start_hint),
                onClick = { host.startTour() },
            ),
        )
    }

    private fun callRows(settings: LauncherSettings): List<SettingRow> = buildList {
        add(
            SettingRow.Navigate(
                title = getString(R.string.settings_sos_number),
                subtitle = if (settings.sosUsable) "${sosDisplayName(requireContext(), settings.sosName)} · ${settings.sosNumber}"
                           else getString(R.string.settings_sos_number_empty),
                onClick = ::editSosNumber,
            )
        )
        add(
            SettingRow.Navigate(
                title = getString(R.string.settings_auto_answer),
                subtitle = settings.autoAnswerNames.takeIf { it.isNotEmpty() }?.joinToString(", ")
                    ?: getString(R.string.settings_auto_answer_none),
                onClick = { host.show(Screen.AUTO_ANSWER) },
            )
        )
        add(
            SettingRow.Toggle(
                title = getString(R.string.settings_auto_speaker),
                subtitle = getString(R.string.settings_auto_speaker_hint),
                on = settings.autoSpeaker,
                onToggle = { viewModel.updateSettings { it.copy(autoSpeaker = !it.autoSpeaker) } },
            )
        )
        add(
            SettingRow.Toggle(
                title = getString(R.string.settings_outgoing_delay),
                subtitle = getString(R.string.settings_outgoing_delay_hint),
                on = settings.outgoingDelayEnabled,
                onToggle = {
                    viewModel.updateSettings { it.copy(outgoingDelayEnabled = !it.outgoingDelayEnabled) }
                },
            )
        )
        if (settings.outgoingDelayEnabled) {
            // Csak bekapcsolva latszik: kikapcsolt kesleltetesnel egy "ido"
            // sor csak azt sugallna, hogy mukodik valami, ami nem mukodik.
            add(
                SettingRow.Navigate(
                    title = getString(R.string.settings_outgoing_delay_time),
                    subtitle = getString(
                        R.string.settings_outgoing_delay_seconds,
                        OutgoingCallDelay.secondsFor(true, settings.outgoingDelaySeconds),
                    ),
                    onClick = ::editOutgoingDelay,
                )
            )
        }
    }

    private fun handlingRows(settings: LauncherSettings): List<SettingRow> {
        // A hosszu gombnyomas MELLETT a helye: mindketto ugyanaz a csalad -
        // veletlen erintes ellen ved.
        val vanErzekelo = host.hasProximitySensor
        return listOf(
            SettingRow.Toggle(
                title = getString(R.string.settings_long_press),
                subtitle = getString(R.string.settings_long_press_hint),
                on = settings.longPressMode,
                onToggle = { viewModel.updateSettings { it.copy(longPressMode = !it.longPressMode) } },
            ),
            SettingRow.Toggle(
                title = getString(R.string.settings_touch_guard),
                subtitle = getString(
                    if (vanErzekelo) R.string.settings_touch_guard_hint
                    else R.string.settings_touch_guard_missing
                ),
                on = settings.touchGuardEnabled && vanErzekelo,
                onToggle = {
                    // Erzekelo nelkul a kapcsolo hazudna: bekapcsolva latszana, es
                    // nem vedene semmitol.
                    if (vanErzekelo) {
                        viewModel.updateSettings { it.copy(touchGuardEnabled = !it.touchGuardEnabled) }
                    }
                },
            ),
            SettingRow.Toggle(
                title = getString(R.string.settings_finger_scroll),
                subtitle = getString(
                    if (settings.fingerScrollEnabled) R.string.settings_finger_scroll_on
                    else R.string.settings_finger_scroll_off
                ),
                on = settings.fingerScrollEnabled,
                onToggle = {
                    viewModel.updateSettings { it.copy(fingerScrollEnabled = !it.fingerScrollEnabled) }
                },
            ),
            SettingRow.Toggle(
                title = getString(R.string.settings_lock_screen),
                subtitle = getString(R.string.settings_lock_screen_hint),
                on = settings.lockScreenEnabled,
                onToggle = {
                    viewModel.updateSettings { it.copy(lockScreenEnabled = !it.lockScreenEnabled) }
                },
            ),
            SettingRow.Toggle(
                title = getString(R.string.settings_flash),
                subtitle = getString(R.string.settings_flash_hint),
                on = settings.flashEnabled,
                onToggle = { viewModel.updateSettings { it.copy(flashEnabled = !it.flashEnabled) } },
            ),
            SettingRow.Toggle(
                title = getString(R.string.settings_mms_send),
                subtitle = getString(R.string.settings_mms_send_hint),
                on = settings.mmsSendEnabled,
                onToggle = { viewModel.updateSettings { it.copy(mmsSendEnabled = !it.mmsSendEnabled) } },
            ),
            SettingRow.Toggle(
                title = getString(R.string.settings_top_strip),
                subtitle = getString(R.string.settings_top_strip_hint),
                on = settings.topStripEnabled,
                onToggle = { viewModel.updateSettings { it.copy(topStripEnabled = !it.topStripEnabled) } },
            ),
            *bottomBarRows(settings).toTypedArray(),
            SettingRow.Toggle(
                title = getString(R.string.settings_back_home),
                subtitle = getString(R.string.settings_back_home_hint),
                on = settings.backAlwaysHome,
                onToggle = { viewModel.updateSettings { it.copy(backAlwaysHome = !it.backAlwaysHome) } },
            ),
            keyboardRow(settings),
        )
    }

    /** Az alsó sáv három állása, választógombként: egyszerre egy él. */
    private fun bottomBarRows(settings: LauncherSettings): List<SettingRow> =
        hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.values().map { mode ->
            SettingRow.Toggle(
                title = getString(
                    when (mode) {
                        hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.OFF -> R.string.settings_bottom_bar_off
                        hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.THIN -> R.string.settings_bottom_bar_thin
                        hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.LARGE -> R.string.settings_bottom_bar_large
                    }
                ),
                subtitle = getString(
                    when (mode) {
                        hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.OFF -> R.string.settings_bottom_bar_off_hint
                        hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.THIN -> R.string.settings_bottom_bar_thin_hint
                        hu.steintyqsou.grannylauncher.core.GuardPolicy.BottomBar.LARGE -> R.string.settings_bottom_bar_large_hint
                    }
                ),
                on = settings.bottomBar == mode,
                onToggle = { viewModel.updateSettings { it.copy(bottomBar = mode) } },
            )
        }

    /**
     * Külső billentyűzet. Saját kiosztás nélküli nyelvnél (kínai, japán…)
     * kötelező: a kapcsoló bekapcsolva áll, és nem billen át.
     */
    private fun keyboardRow(settings: LauncherSettings): SettingRow {
        val language = host.preferences.appLanguage().code
        val forced = !KeyboardChoice.ownSupported(language)
        return SettingRow.Toggle(
            title = getString(R.string.settings_system_keyboard),
            subtitle = getString(
                if (forced) R.string.settings_system_keyboard_forced else R.string.settings_system_keyboard_hint
            ),
            on = KeyboardChoice.useSystem(settings.systemKeyboard, language),
            onToggle = {
                if (!forced) viewModel.updateSettings { it.copy(systemKeyboard = !it.systemKeyboard) }
            },
        )
    }

    private fun bridgeSummary(settings: LauncherSettings): String {
        val status = hu.steintyqsou.grannylauncher.radio.RadioHub.bridgeStatus
        return when {
            hu.steintyqsou.grannylauncher.radio.RadioHub.bridgeDefaults -> getString(R.string.bridge_defaults_short)
            status != null && status.mdnsName.isNotBlank() -> status.mdnsName
            else -> settings.radioAddress.ifBlank { getString(R.string.settings_radio_address_any) }
        }
    }

    private fun radioRows(settings: LauncherSettings): List<SettingRow> {
        val gombok = host.preferences.remoteBindings.size
        return listOf(
            SettingRow.Toggle(
                title = getString(R.string.settings_bridge_enabled),
                subtitle = getString(R.string.settings_bridge_enabled_hint),
                on = settings.bridgeEnabled,
                onToggle = {
                    viewModel.updateSettings { it.copy(bridgeEnabled = !it.bridgeEnabled) }
                    hu.steintyqsou.grannylauncher.radio.RadioService.sync(requireContext())
                },
            ),
            SettingRow.Navigate(
                title = getString(R.string.settings_radio),
                subtitle = if (gombok > 0) getString(R.string.settings_radio_count, gombok)
                           else getString(R.string.settings_radio_none),
                onClick = { host.show(Screen.REMOTE) },
            ),
            SettingRow.Navigate(
                title = getString(R.string.bridge_title),
                subtitle = bridgeSummary(settings),
                onClick = { host.show(Screen.SETTINGS_BRIDGE) },
            ),
        )
    }
    /** Ami a négy lépésből most hiányzik — a sor felirata és a végigkérés is ebből él. */
    private fun missingSteps(): Set<PermissionWalk.Step> {
        val context = requireContext()
        return buildSet {
            if (host.missingPermissions().isNotEmpty()) add(PermissionWalk.Step.RUNTIME)
            if (!DefaultDialer.isDefault(context)) add(PermissionWalk.Step.DIALER)
            if (!DefaultSms.isDefault(context)) add(PermissionWalk.Step.SMS)
            if (host.lock.state != LockState.LOCKED) add(PermissionWalk.Step.GUARD)
            if (!BatteryOptimization.isExempt(context)) add(PermissionWalk.Step.BATTERY)
        }
    }

    private fun stepName(step: PermissionWalk.Step): String = getString(
        when (step) {
            PermissionWalk.Step.RUNTIME -> R.string.settings_perm_runtime
            PermissionWalk.Step.DIALER -> R.string.settings_perm_dialer
            PermissionWalk.Step.SMS -> R.string.settings_perm_sms
            PermissionWalk.Step.GUARD -> R.string.settings_perm_guard
            PermissionWalk.Step.BATTERY -> R.string.settings_perm_battery
        }
    )

    /** Igaz, amíg az „Engedélyek megadása" végigkérése tart. */
    private var walking = false
    private val asked = mutableSetOf<PermissionWalk.Step>()

    private fun startPermissionWalk() {
        walking = true
        asked.clear()
        continueWalk()
    }

    /**
     * A következő hiányzó lépés. Minden lépés egy másik alkalmazás képernyője;
     * visszatérve az `onResume` hív ide újra. Ha egy lépés meg sem nyílt, nem
     * várunk a visszatérésre — azonnal jön a következő.
     */
    private fun continueWalk() {
        if (!walking || !isAdded) return
        val step = PermissionWalk.next(missingSteps(), asked)
        if (step == null) {
            walking = false
            val done = missingSteps().isEmpty()
            toast(if (done) R.string.settings_permissions_done else R.string.settings_permissions_left)
            viewModel.settings.value?.let(::render)
            return
        }
        asked += step
        val opened = when (step) {
            PermissionWalk.Step.RUNTIME -> host.requestMissingPermissions()
            PermissionWalk.Step.DIALER -> {
                // A valaszto egy masik csomage, amit a védett mód zar kizarna; az
                // onStart visszazar.
                host.lock.releaseLock()
                DefaultDialer.requestRole(requireActivity())
            }
            PermissionWalk.Step.SMS -> {
                host.lock.releaseLock()
                DefaultSms.requestRole(requireActivity())
            }
            PermissionWalk.Step.GUARD -> host.lock.openGuardSettings()
            PermissionWalk.Step.BATTERY -> runCatching {
                startActivity(BatteryOptimization.requestIntent(requireContext()))
                true
            }.getOrDefault(false)
        }
        if (!opened) continueWalk()
    }

    private fun toast(res: Int) {
        android.widget.Toast.makeText(requireContext(), res, android.widget.Toast.LENGTH_LONG).show()
    }

    /**
     * Rendszerbeállítás megnyitása. Admin módban vagyunk, tehát az őrző
     * szünetel, és a Beállítások alkalmazást nem dobja ki. Visszatérve az
     * `onResume` frissíti a sorokat.
     */
    private fun openSystemSetting(open: () -> Boolean) {
        if (!open()) toast(R.string.action_failed)
    }
    /**
     * SOS-szám és -név megadása a saját billentyűzettel.
     *
     * Előbb a szám, utána a név: a név a szám eredményfigyelőjéből indul, mert
     * a két képernyő egymás után jön, nem egyszerre.
     */
    private fun editSosNumber() {
        val settings = viewModel.settings.value ?: LauncherSettings()
        host.showTextInput(
            requestKey = REQ_SOS_NUMBER,
            title = getString(R.string.settings_sos_number),
            initial = settings.sosNumber,
            layout = Keyboard.Layout.PHONE,
            maxLength = Keyboard.MAX_PHONE,
        )
    }

    private fun editOutgoingDelay() {
        val settings = viewModel.settings.value ?: LauncherSettings()
        host.showTextInput(
            requestKey = REQ_DELAY,
            title = getString(R.string.settings_outgoing_delay_time),
            initial = OutgoingCallDelay.secondsFor(true, settings.outgoingDelaySeconds).toString(),
            layout = Keyboard.Layout.SIGNS,
            maxLength = 2,
        )
    }

    private fun askSosName() {
        val settings = viewModel.settings.value ?: LauncherSettings()
        host.showTextInput(
            requestKey = REQ_SOS_NAME,
            title = getString(R.string.keyboard_name_title),
            initial = settings.sosName,
            layout = Keyboard.Layout.LETTERS,
            maxLength = Keyboard.MAX_NAME,
        )
    }

    /**
     * A rendszerbeállításokból visszatérve újra kell rajzolni: az őrző és a
     * kezdőképernyő állapota nem a launcher beállítása, a figyelő nem veszi észre.
     */
    override fun onResume() {
        super.onResume()
        viewModel.settings.value?.let(::render)
        // Visszaterve egy rendszer-parbeszedbol: jon a kovetkezo hianyzo lepes.
        continueWalk()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_SECTION = "szakasz"

        /** [section]: [Screen.SETTINGS] a főoldal, vagy az egyik almenü. */
        fun newInstance(section: Screen) = SettingsFragment().apply {
            arguments = androidx.core.os.bundleOf(ARG_SECTION to section.name)
        }

        private const val REQ_SOS_NUMBER = "sos_number"
        private const val REQ_SOS_NAME = "sos_name"
        private const val REQ_DELAY = "outgoing_delay"
    }
}
