package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import hu.steintyqsou.grannylauncher.core.OutgoingCallDelay
import hu.steintyqsou.grannylauncher.databinding.FragmentCallCountdownBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A képernyőről indított hívás visszaszámlálása.
 *
 * A nagy gombokat véletlenül is el lehet találni; ez az a néhány másodperc,
 * amikor a hívás még visszavonható. Csak a képernyőről indított hívásra
 * vonatkozik — az SOS-nek saját visszaszámlálása van, a rádiós gombnak pedig
 * pont az a dolga, hogy azonnal történjen valami.
 */
class CallCountdownFragment : Fragment() {

    private var _binding: FragmentCallCountdownBinding? = null
    private val binding get() = _binding!!

    private val host get() = requireActivity() as MainActivity

    private val name get() = requireArguments().getString(ARG_NAME).orEmpty()
    private val number get() = requireArguments().getString(ARG_NUMBER).orEmpty()
    private val seconds get() = requireArguments().getInt(ARG_SECONDS, OutgoingCallDelay.DEFAULT_SECONDS)

    /** Igaz, ha a hívás elindult vagy a felhasználó lefújta — így csak egyszer fut le. */
    private var done = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCallCountdownBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.callerName.text = name
        binding.callerNumber.text = number
        binding.countdown.text = seconds.toString()

        // A MEGSE SZANDEKOSAN koppintasra megy, hosszu gombnyomas modban is: ez
        // a vesznek. Ha nyomva kellene tartani, a hivas kozben indulna el.
        binding.cancel.setOnClickListener {
            if (done) return@setOnClickListener
            done = true
            host.dismissOverlay()
        }
        // A "Hivas most" a nagyi gombja: a beallitott nyomasmod szerint indul,
        // mint minden mas, ami hivast kezdemenyez.
        binding.callNow.onPress(host.pressMode) { callNow() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var left = seconds
                while (left > 0 && !done) {
                    binding.countdown.text = left.toString()
                    delay(1_000)
                    left--
                }
                callNow()
            }
        }
    }

    private fun callNow() {
        if (done) return
        done = true
        host.placeCallNow(number)
        host.dismissOverlay()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_NAME = "name"
        private const val ARG_NUMBER = "number"
        private const val ARG_SECONDS = "seconds"

        fun newInstance(name: String, number: String, seconds: Int) =
            CallCountdownFragment().apply {
                arguments = bundleOf(
                    ARG_NAME to name,
                    ARG_NUMBER to number,
                    ARG_SECONDS to seconds,
                )
            }
    }
}
