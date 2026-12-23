package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.lifecycleScope
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.BridgeProtocol
import hu.steintyqsou.grannylauncher.core.BridgeStatus
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.databinding.FragmentSettingsBinding
import hu.steintyqsou.grannylauncher.radio.BridgeClient
import hu.steintyqsou.grannylauncher.radio.RadioHub
import hu.steintyqsou.grannylauncher.radio.RadioService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A rádiós híd beállításai (a Rádiós gombok alatt, csak admin módban).
 *
 * ```
 * Híd beállításai
 *  ├ Állapot (koppintva frissül)
 *  ├ Beállító oldal megnyitása  ── a híd weboldala: jelszó, Wi-Fi, név
 *  ├ Híd keresése a hálózaton
 *  ├ Cím, port, takarékos figyelés
 *  └ A híd mostani jelszava (ezzel lép be a telefon az oldalra)
 * ```
 */
class BridgeSettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var arrows: ScrollArrows

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity
    private val settings get() = viewModel.settings.value ?: LauncherSettings()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        arrows = ScrollArrows(binding.arrows.scrollUp, binding.arrows.scrollDown, binding.arrows.root)
        arrows.bindTo(binding.scroller, settings.fingerScrollEnabled)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        binding.title.screenTitle.text = getString(R.string.bridge_title)
        binding.back.root.onPress(host.pressMode) { host.goBack(Screen.SETTINGS_BRIDGE.backTarget()) }
        for (key in TEXT_KEYS) {
            setFragmentResultListener(key) { k, bundle ->
                onText(k, bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty())
            }
        }
        viewModel.settings.observe(viewLifecycleOwner) { render() }
        refreshStatus()
    }

    private fun render() {
        val b = _binding ?: return
        b.items.bindSettings(rows(), host.pressMode)
    }

    private fun rows(): List<SettingRow> = buildList {
        val s = settings
        add(statusRow())
        add(
            SettingRow.Navigate(
                title = getString(R.string.bridge_web_open),
                subtitle = getString(R.string.bridge_web_open_hint),
                onClick = { host.show(Screen.BRIDGE_WEB) },
            )
        )
        add(
            SettingRow.Action(
                title = getString(R.string.bridge_discover),
                subtitle = if (searching) getString(R.string.bridge_searching) else getString(R.string.bridge_discover_hint),
                onClick = ::discover,
            )
        )
        found?.let { list ->
            if (list.isEmpty()) {
                add(SettingRow.Navigate(getString(R.string.bridge_none_found), getString(R.string.bridge_none_found_hint), onClick = {}))
            }
            list.forEach { st ->
                add(
                    SettingRow.Action(
                        title = getString(R.string.bridge_found, st.name.ifBlank { st.host.ifBlank { st.source } }),
                        subtitle = listOf(st.mdnsName, st.source).filter { it.isNotBlank() }.joinToString(" · "),
                        onClick = { pick(st) },
                    )
                )
            }
        }
        add(
            SettingRow.Navigate(
                title = getString(R.string.settings_radio_address),
                subtitle = s.radioAddress.ifBlank { getString(R.string.settings_radio_address_any) },
                onClick = { ask(REQ_ADDRESS, R.string.settings_radio_address, s.radioAddress, 63) },
            )
        )
        add(
            SettingRow.Navigate(
                title = getString(R.string.settings_radio_port),
                subtitle = s.radioPort.toString(),
                onClick = { ask(REQ_PORT, R.string.settings_radio_port, s.radioPort.toString(), 5) },
            )
        )
        add(
            SettingRow.Toggle(
                title = getString(R.string.settings_radio_saving),
                subtitle = getString(R.string.settings_radio_saving_hint),
                on = s.radioPowerSaving,
                onToggle = {
                    viewModel.updateSettings { it.copy(radioPowerSaving = !it.radioPowerSaving) }
                    RadioService.sync(requireContext())
                },
            )
        )
        add(
            SettingRow.Navigate(
                title = getString(R.string.bridge_password_known),
                subtitle = getString(
                    if (host.preferences.bridgePassword == BridgeProtocol.DEFAULT_PASSWORD) R.string.bridge_password_factory
                    else R.string.bridge_password_custom
                ),
                onClick = { ask(REQ_KNOWN_PASS, R.string.bridge_password_known, "", 63) },
            )
        )
    }

    private fun statusRow(): SettingRow {
        val st = status
        val subtitle = when {
            querying -> getString(R.string.bridge_searching)
            st == null -> getString(R.string.bridge_status_offline)
            st.firmware < 2 -> getString(R.string.bridge_status_v1)
            else -> buildList {
                if (st.defaults) add(getString(R.string.bridge_defaults_short))
                add(
                    if (st.onHomeNetwork) getString(R.string.bridge_status_sta, st.ssid, st.rssi ?: 0)
                    else getString(R.string.bridge_status_ap, st.apSsid)
                )
                if (st.mdnsName.isNotBlank()) add(st.mdnsName)
                add("fw ${st.firmware}")
            }.joinToString(" · ")
        }
        return SettingRow.Navigate(
            title = getString(if (st != null) R.string.bridge_status_online else R.string.bridge_status),
            subtitle = subtitle,
            onClick = ::refreshStatus,
        )
    }

    private fun refreshStatus() {
        querying = true
        render()
        val address = settings.radioAddress
        val port = settings.radioPort
        val client = BridgeClient(requireContext().applicationContext)
        viewLifecycleOwner.lifecycleScope.launch {
            val st = withContext(Dispatchers.IO) { client.query(address, port) }
            querying = false
            status = st
            st?.let(RadioHub::onBridgeStatus)
            render()
        }
    }

    private fun discover() {
        if (searching) return
        searching = true
        render()
        val client = BridgeClient(requireContext().applicationContext)
        val port = settings.radioPort
        viewLifecycleOwner.lifecycleScope.launch {
            found = withContext(Dispatchers.IO) { client.discover(port) }
            searching = false
            render()
        }
    }

    /** A megtalált híd címe: otthoni hálózaton az mDNS-név (az IP változhat), egyébként az IP. */
    private fun pick(st: BridgeStatus) {
        val address = if (st.onHomeNetwork && st.mdnsName.isNotBlank()) st.mdnsName else st.source
        viewModel.updateSettings { it.copy(radioAddress = address) }
        RadioService.sync(requireContext())
        found = null
        status = st
        Toast.makeText(requireContext(), getString(R.string.bridge_picked, address), Toast.LENGTH_LONG).show()
        render()
    }

    private fun ask(key: String, title: Int, initial: String, max: Int) {
        host.showTextInput(
            requestKey = key,
            title = getString(title),
            initial = initial,
            layout = Keyboard.Layout.LETTERS,
            maxLength = max,
            // Cim, port, jelszo: technikai mezo, a telefon billentyuzete valo hozza.
            systemKeyboard = true,
        )
    }

    private fun onText(key: String, text: String) {
        when (key) {
            REQ_ADDRESS -> {
                viewModel.updateSettings { it.copy(radioAddress = text.trim().lowercase(java.util.Locale.ROOT)) }
                RadioService.sync(requireContext())
                refreshStatus()
            }
            REQ_PORT -> {
                val port = text.trim().toIntOrNull()?.takeIf { it in 1..65535 }
                if (port == null) {
                    Toast.makeText(requireContext(), R.string.settings_radio_port_bad, Toast.LENGTH_LONG).show()
                } else {
                    viewModel.updateSettings { it.copy(radioPort = port) }
                }
            }
            REQ_KNOWN_PASS -> if (text.isNotEmpty()) host.preferences.bridgePassword = text
        }
        render()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        // Kepernyovaltaskor (szovegbevitel) uj fragment jon: folyamat-szinten tartjuk.
        @Volatile private var status: BridgeStatus? = null
        @Volatile private var found: List<BridgeStatus>? = null
        @Volatile private var searching = false
        @Volatile private var querying = false

        private const val REQ_ADDRESS = "bridge_address"
        private const val REQ_PORT = "bridge_port"
        private const val REQ_KNOWN_PASS = "bridge_known_pass"

        private val TEXT_KEYS = listOf(REQ_ADDRESS, REQ_PORT, REQ_KNOWN_PASS)
    }
}
