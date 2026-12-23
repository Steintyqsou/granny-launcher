package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.databinding.FragmentSosBinding
import hu.steintyqsou.grannylauncher.telephony.ActionRouter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Segítségkérés visszaszámlálással. A visszaszámlálás azért van, hogy a véletlen
 * megnyomás visszavonható legyen — a VISSZA gomb leállítja.
 */
class SosFragment : Fragment() {

    private var _binding: FragmentSosBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private var called = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentSosBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val settings = viewModel.settings.value ?: LauncherSettings()
        val mode = PressMode.of(settings)
        binding.back.root.onPress(mode) { host.goBack(Screen.HOME) }
        binding.sosHeadline.text = getString(R.string.sos_headline, sosDisplayName(requireContext(), settings.sosName))
        binding.sosNumber.text =
            if (settings.sosUsable) settings.sosNumber else getString(R.string.sos_no_number)
        // Bemutato / kepernyokep: kitalalt nev es szam, es hivas sincs.
        if (viewModel.demoMode) {
            viewModel.favorites.value?.firstOrNull()?.let {
                binding.sosHeadline.text = getString(R.string.sos_headline, it.name)
                binding.sosNumber.text = it.number
            }
        }
        binding.sosNow.onPress(mode) { placeCall(settings) }

        if (!settings.sosUsable && !viewModel.demoMode) {
            // Szam nelkul nincs mit visszaszamolni. A gomb marad, de nem hazudik:
            // megnyomva megmondja, mi hianyzik.
            binding.sosCountdown.visibility = View.INVISIBLE
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var left = settings.sosCountdownSeconds
                while (left > 0) {
                    binding.sosCountdown.text = left.toString()
                    delay(1_000)
                    left--
                }
                binding.sosCountdown.text = "0"
                placeCall(settings)
            }
        }
    }

    private fun placeCall(settings: LauncherSettings) {
        if (called) return
        if (viewModel.demoMode) return
        if (!settings.sosUsable) {
            Toast.makeText(requireContext(), R.string.sos_no_number, Toast.LENGTH_LONG).show()
            return
        }
        called = true
        // Segitsegkeresnel a telefon nincs a fulhoz emelve - kihangositas nelkul
        // a hivas felepulne, es a masik fel hiaba beszelne.
        host.requestSpeakerWhenActive()
        val outcome = host.actions.placeCall(settings.sosNumber)
        if (outcome == ActionRouter.Outcome.FAILED) {
            called = false
            Toast.makeText(requireContext(), R.string.action_failed, Toast.LENGTH_LONG).show()
        } else {
            hu.steintyqsou.grannylauncher.alert.AlertCenter.report(
                requireContext(),
                hu.steintyqsou.grannylauncher.core.alert.AlertEvent.SOS_STARTED,
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

/**
 * Az SOS-hívott neve kiírva. Ha nem adtak meg nevet, az alapérték („Segítség”)
 * a launcher nyelvén jelenik meg, nem magyarul beégetve.
 */
fun sosDisplayName(context: android.content.Context, stored: String): String =
    if (stored == hu.steintyqsou.grannylauncher.core.LauncherSettings.DEFAULT_SOS_NAME) {
        context.getString(hu.steintyqsou.grannylauncher.R.string.home_sos)
    } else {
        stored
    }
