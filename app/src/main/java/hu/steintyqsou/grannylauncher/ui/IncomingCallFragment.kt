package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.core.CallerLabel
import hu.steintyqsou.grannylauncher.databinding.FragmentIncomingBinding
import hu.steintyqsou.grannylauncher.core.CallPhase
import hu.steintyqsou.grannylauncher.telephony.CallHub
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Bejövő hívás. Két nagy gomb, semmi más — csengéskor nincs idő keresgélni.
 *
 * Ha a hívó rajta van az automatikus fogadás listáján, visszaszámlálás után
 * magától felveszi. A visszaszámlálás látszik, hogy ne legyen meglepetés.
 */
class IncomingCallFragment : Fragment() {

    private var _binding: FragmentIncomingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentIncomingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val number = viewModel.resolveCallerNumber(CallHub.current.number)
        val settings = viewModel.settings.value ?: LauncherSettings()
        val sorok = CallerLabel.of(
            number = number,
            contacts = viewModel.contacts.value.orEmpty(),
            unknownLabel = getString(R.string.phone_unknown),
            networkName = CallHub.current.callerName,
        )
        val name = sorok.title

        binding.callerName.text = sorok.title
        binding.callerNumber.text = sorok.subtitle
        binding.callerNumber.visibility =
            if (sorok.subtitle.isEmpty()) View.GONE else View.VISIBLE

        val mode = PressMode.of(settings)
        binding.answerButton.onPress(mode) { answer(settings, speaker = settings.autoSpeaker) }
        binding.rejectButton.onPress(mode) { host.actions.rejectCall() }

        if (!settings.autoAnswers(name)) return

        binding.autoRow.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var left = settings.autoAnswerCountdownSeconds
                while (left > 0 && CallHub.current.phase == CallPhase.RINGING) {
                    binding.autoCountdown.text = left.toString()
                    delay(1_000)
                    left--
                }
                // Automatikus fogadasnal MINDIG kihangositunk: a telefon ilyenkor
                // nincs a nagyi fulehez emelve, tehat fulhallgatoban senki nem
                // hallana - a hivas felvenne magat, es nema maradna.
                if (CallHub.current.phase == CallPhase.RINGING) answer(settings, speaker = true)
            }
        }
    }

    private fun answer(settings: LauncherSettings, speaker: Boolean) {
        if (speaker) host.requestSpeakerWhenActive()
        host.actions.answerCall()
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
