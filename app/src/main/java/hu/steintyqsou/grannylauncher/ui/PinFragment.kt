package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.databinding.FragmentPinBinding

/**
 * A rejtett admin-belépő PIN rácsa.
 *
 * Ha még nincs beállított PIN, ez a képernyő BEÁLLÍTJA — kétszeri megadással.
 * Enélkül az első indításkor senki nem tudna bejutni a beállításokba.
 */
class PinFragment : Fragment() {

    private var _binding: FragmentPinBinding? = null
    private val binding get() = _binding!!

    private val host get() = requireActivity() as MainActivity

    private var entered = StringBuilder()
    private var firstEntry: String? = null

    private val settingUp: Boolean get() = !host.preferences.hasPin

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentPinBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        buildGrid()
        showMessage(if (settingUp) R.string.pin_set else R.string.pin_enter, error = false)
        renderMask()
    }

    private fun buildGrid() {
        val labels = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "")
        val grid = binding.pinGrid
        grid.removeAllViews()
        grid.columnCount = 3
        grid.rowCount = 4

        labels.forEachIndexed { index, label ->
            val key = layoutInflater.inflate(R.layout.item_pin_key, grid, false) as TextView
            key.text = label
            if (label.isEmpty()) {
                key.background = null
                key.isClickable = false
            } else {
                key.onPress(host.pressMode) { onKey(label) }
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = 0
                columnSpec = GridLayout.spec(index % 3, 1, 1f)
                rowSpec = GridLayout.spec(index / 3, 1, 1f)
                setMargins(5, 5, 5, 5)
            }
            key.gravity = Gravity.CENTER
            grid.addView(key, params)
        }
    }

    private fun onKey(label: String) {
        if (label == "⌫") {
            if (entered.isNotEmpty()) entered.deleteCharAt(entered.length - 1)
            renderMask()
            return
        }
        if (entered.length >= MAX_PIN) return
        entered.append(label)
        renderMask()
        if (entered.length >= MIN_PIN) evaluate()
    }

    /**
     * A PIN hossza nem fix: amint eléri a minimumot, minden további jegynél
     * megnézzük, jó-e. Így a felhasználó tetszőleges hosszú PIN-t adhat, és nem
     * árulja el a képernyő, hány jegyű az igazi.
     */
    private fun evaluate() {
        val pin = entered.toString()

        if (settingUp) {
            val first = firstEntry
            if (first == null) return
            if (pin.length < first.length) return
            if (pin == first) {
                host.preferences.setPin(pin)
                host.onPinAccepted()
            } else {
                reset(R.string.pin_mismatch, error = true)
                firstEntry = null
            }
            return
        }

        if (host.preferences.checkPin(pin)) host.onPinAccepted()
        else if (pin.length >= MAX_PIN) {
            reset(R.string.pin_wrong, error = true)
            hu.steintyqsou.grannylauncher.alert.AlertCenter.report(
                requireContext(),
                hu.steintyqsou.grannylauncher.core.alert.AlertEvent.WRONG_PIN,
            )
        }
    }

    /** Beállításnál az OK gomb helyett a hosszú megadás zárja az első lépést. */
    private fun confirmFirstEntry() {
        firstEntry = entered.toString()
        entered = StringBuilder()
        showMessage(R.string.pin_repeat, error = false)
        renderMask()
    }

    private fun reset(messageRes: Int, error: Boolean) {
        entered = StringBuilder()
        showMessage(messageRes, error)
        renderMask()
    }

    private fun showMessage(messageRes: Int, error: Boolean) {
        binding.pinMessage.setText(messageRes)
        binding.pinMessage.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (error) R.color.pin_error else R.color.text_secondary,
            )
        )
    }

    private fun renderMask() {
        binding.pinMask.text =
            "•".repeat(entered.length).ifEmpty { getString(R.string.pin_placeholder) }
        binding.pinCancel.setText(
            if (settingUp && firstEntry == null && entered.length >= MIN_PIN) R.string.settings_save
            else R.string.settings_cancel
        )
        binding.pinCancel.onPress(host.pressMode) {
            if (settingUp && firstEntry == null && entered.length >= MIN_PIN) confirmFirstEntry()
            else host.dismissOverlay()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val MIN_PIN = 4
        const val MAX_PIN = 8
    }
}
