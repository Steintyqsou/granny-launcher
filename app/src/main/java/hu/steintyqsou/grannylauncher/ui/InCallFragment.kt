package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.CallDuration
import hu.steintyqsou.grannylauncher.core.DialPad
import hu.steintyqsou.grannylauncher.core.CallerLabel
import hu.steintyqsou.grannylauncher.databinding.FragmentInCallBinding
import hu.steintyqsou.grannylauncher.databinding.ItemDialKeyBinding
import hu.steintyqsou.grannylauncher.core.CallTiming
import hu.steintyqsou.grannylauncher.telephony.CallHub
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Folyamatban lévő hívás: kihangosítás, billentyűzet, lerakás. */
class InCallFragment : Fragment() {

    private var _binding: FragmentInCallBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private var speakerOn = false
    private var keysOpen = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentInCallBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val number = viewModel.resolveCallerNumber(CallHub.current.number)
        val sorok = CallerLabel.of(
            number = number,
            contacts = viewModel.contacts.value.orEmpty(),
            unknownLabel = getString(R.string.phone_unknown),
            networkName = CallHub.current.callerName,
        )
        binding.callName.text = sorok.title
        binding.callNumber.text = sorok.subtitle
        binding.callNumber.visibility =
            if (sorok.subtitle.isEmpty()) View.GONE else View.VISIBLE

        // A gomb a TENYLEGES hangutvonalat mutassa, ne a beallitast: a beallitasbol
        // olvasva mar a nulladik masodpercben kihangositottnak latszana, holott a
        // rendszer meg fulhallgaton szol. Kihangositva indul semmi - csak ha
        // tenyleg atkapcsolt.
        speakerOn = host.actions.isSpeakerphoneOn()
        renderSpeaker()

        startTicker()

        val mode = host.pressMode
        binding.speakerButton.onPress(mode) {
            speakerOn = !speakerOn
            host.actions.setSpeakerphone(speakerOn)
            renderSpeaker()
        }
        binding.hangupButton.onPress(mode) { host.actions.hangUp() }
        binding.keysButton.onPress(mode) { toggleKeys() }

        buildKeys()
    }

    /**
     * A vonalidő és a kihangosítás-gomb állapota másodpercenként frissül.
     *
     * A gombot azért kell újra és újra megnézni, mert a kihangosítást nem csak
     * ez a képernyő kapcsolhatja: az automatikus fogadás és a SOS három
     * másodperccel a vonal létrejötte után kapcsol, és a gombnak akkor is
     * követnie kell.
     */
    private fun startTicker() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val snapshot = CallHub.current
                    val elapsed = CallTiming.elapsed(
                        snapshot.connectTimeMillis,
                        System.currentTimeMillis(),
                    )

                    if (CallTiming.isConnected(snapshot.connectTimeMillis)) {
                        binding.callLabel.setText(R.string.call_in_progress)
                        binding.callTimer.text = CallDuration.format(elapsed)
                        binding.callTimer.visibility = View.VISIBLE
                    } else {
                        // Kicsenges: a masik fel MEG NEM vette fel, tehat nincs
                        // vonalido. Nullat kiirva ugy nezne ki, mintha mar
                        // beszelnenek, csak eppen nem telik az ido.
                        binding.callLabel.setText(R.string.call_dialing)
                        binding.callTimer.visibility = View.GONE
                    }

                    val actual = host.actions.isSpeakerphoneOn()
                    if (actual != speakerOn) {
                        speakerOn = actual
                        renderSpeaker()
                    }
                    delay(CallDuration.millisUntilNextSecond(elapsed))
                }
            }
        }
    }

    private fun toggleKeys() {
        keysOpen = !keysOpen
        binding.inCallKeys.visibility = if (keysOpen) View.VISIBLE else View.GONE
        binding.callSpacer.visibility = if (keysOpen) View.GONE else View.VISIBLE
        binding.callHeader.visibility = if (keysOpen) View.GONE else View.VISIBLE
        binding.keysLabel.setText(if (keysOpen) R.string.call_keypad_close else R.string.call_keypad)

        // Nyitott billentyuzetnel a ket nagy gomb alacsonyabb es vizszintes,
        // kulonben nem ferne ki a racs.
        val height = resources.getDimensionPixelSize(
            if (keysOpen) R.dimen.call_button_small else R.dimen.call_button_large
        )
        for (button in listOf(binding.speakerButton, binding.hangupButton)) {
            button.layoutParams = button.layoutParams.apply { this.height = height }
            button.orientation =
                if (keysOpen) android.widget.LinearLayout.HORIZONTAL
                else android.widget.LinearLayout.VERTICAL
        }
        binding.callName.textSize = if (keysOpen) 34f else 52f
        binding.callNumber.textSize = if (keysOpen) 24f else 30f
    }

    private fun buildKeys() {
        val grid = binding.inCallKeys
        grid.removeAllViews()
        DialPad.KEYS.forEachIndexed { index, key ->
            val item = ItemDialKeyBinding.inflate(layoutInflater, grid, false)
            item.digit.text = key
            item.letters.visibility = View.GONE
            item.root.onPress(host.pressMode) { host.actions.sendDtmf(key) }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = 0
                columnSpec = GridLayout.spec(index % 3, 1, 1f)
                rowSpec = GridLayout.spec(index / 3, 1, 1f)
                setMargins(5, 5, 5, 5)
            }
            grid.addView(item.root, params)
        }
    }

    private fun renderSpeaker() {
        binding.speakerButton.setBackgroundResource(
            if (speakerOn) R.drawable.bg_speaker_on else R.drawable.bg_speaker_off
        )
        val color = requireContext().getColor(
            if (speakerOn) R.color.message_on else R.color.text_soft
        )
        binding.speakerLabel.setTextColor(color)
        binding.speakerIcon.setColorFilter(color)
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
