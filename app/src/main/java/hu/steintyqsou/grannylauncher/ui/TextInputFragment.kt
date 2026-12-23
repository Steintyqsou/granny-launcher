package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResult
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.KeyboardChoice
import java.util.Locale
import hu.steintyqsou.grannylauncher.databinding.FragmentTextInputBinding

/**
 * Szövegbevitel a launcher SAJÁT billentyűzetével.
 *
 * Ez váltja ki a rendszer beviteli ablakát mindenhol: SOS-szám, név, kézzel
 * megadott telefonszám, üzenet. A rendszer billentyűzete apró, és koppintásra
 * azonnal ír — a hosszú gombnyomás mód sem védene tőle.
 *
 * Teljes képernyős, mert a nagy gomboknak hely kell — és mert így a beírt
 * szöveg is nagy betűvel látszik, nem egy keskeny sávban.
 *
 * A telefon billentyűzete is választható: Kezelés → Külső billentyűzet. Saját
 * kiosztás nélküli nyelvnél (kínai, japán…) kötelező — lásd [KeyboardChoice].
 * A technikai mezők (token, jelszó, bróker címe) mindig a telefon
 * billentyűzetét kérik ([ARG_SYSTEM]): kis- és nagybetű, aláhúzás kell hozzájuk.
 */
class TextInputFragment : Fragment() {

    private var _binding: FragmentTextInputBinding? = null
    private val binding get() = _binding!!

    private val host get() = requireActivity() as MainActivity

    private var text: String = ""

    private val requestKey get() = requireArguments().getString(ARG_REQUEST).orEmpty()
    private val maxLength get() = requireArguments().getInt(ARG_MAX, Keyboard.MAX_MESSAGE)

    private val layoutKind: Keyboard.Layout
        get() = Keyboard.Layout.valueOf(
            requireArguments().getString(ARG_LAYOUT) ?: Keyboard.Layout.LETTERS.name
        )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentTextInputBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        text = savedInstanceState?.getString(STATE_TEXT)
            ?: requireArguments().getString(ARG_INITIAL).orEmpty()

        binding.title.text = requireArguments().getString(ARG_TITLE).orEmpty()

        // Kulso billentyuzet: a beallitas szerint, vagy kotelezoen (kinai, japan...).
        useSystem = requireArguments().getBoolean(ARG_SYSTEM) || KeyboardChoice.useSystem(
            host.preferences.read().systemKeyboard,
            host.preferences.appLanguage().code,
        )
        if (useSystem) setUpSystemInput()

        binding.keyboard.pressMode = host.pressMode
        binding.keyboard.language = host.preferences.appLanguage()
        binding.keyboard.layoutKind = layoutKind
        binding.keyboard.onKey = { key ->
            text = Keyboard.type(text, key, binding.keyboard.caps, maxLength)
            renderText()
        }
        binding.keyboard.onBackspace = {
            text = Keyboard.backspace(text)
            renderText()
        }

        binding.cancel.onPress(host.pressMode) {
            hideSystemKeyboard()
            host.dismissOverlay()
        }
        binding.done.onPress(host.pressMode) {
            if (useSystem) {
                text = binding.systemInput.text?.toString().orEmpty()
                hideSystemKeyboard()
            }
            // A SORREND szamit. Az eredmeny szinkron fut le a hivonal, es az
            // egy KOVETKEZO bevitelt nyithat (SOS: a szam utan a nev). Ha a
            // bezaras az eredmeny UTAN jonne, a ket tranzakcio egy kotegben
            // futna: a nev-kepernyo helyett a szamos billentyuzet maradt kint.
            // Ezert elobb a SAJAT bezarasunk kerul sorra (csak ez a fragment,
            // nem "ami eppen fent van"), utana az eredmeny. A commit aszinkron,
            // tehat a fragment itt meg csatolva van, es kuldhet eredmenyt.
            host.dismissOverlay(this)
            setFragmentResult(requestKey, bundleOf(RESULT_TEXT to text))
        }

        if (!useSystem) renderText()
    }

    private var useSystem = false

    private val inputManager
        get() = requireContext().getSystemService(InputMethodManager::class.java)

    /**
     * A telefon billentyűzete egy valódi szövegmezőbe ír. A saját billentyűzet
     * és a nagy előnézet ilyenkor eltűnik — a mező maga mutatja a szöveget.
     */
    private fun setUpSystemInput() {
        binding.previewScroll.visibility = View.GONE
        binding.keyboard.visibility = View.GONE
        val input = binding.systemInput
        input.visibility = View.VISIBLE
        input.inputType = if (requireArguments().getBoolean(ARG_SYSTEM) && layoutKind != Keyboard.Layout.PHONE) {
            // Technikai mezo (token, jelszo, cim): se javitas, se nagybetusites.
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        } else when (layoutKind) {
            Keyboard.Layout.PHONE -> InputType.TYPE_CLASS_PHONE
            Keyboard.Layout.SIGNS -> InputType.TYPE_CLASS_TEXT
            Keyboard.Layout.LETTERS ->
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        input.filters = arrayOf(InputFilter.LengthFilter(maxLength))
        input.setHint(R.string.keyboard_empty_hint)
        input.setText(text)
        input.setSelection(input.text?.length ?: 0)
        // Egysoros mezonel a billentyuzet "Kesz" gombja is lezarja a bevitelt.
        input.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { binding.done.performClick(); true } else false
        }
        input.requestFocus()
        // A billentyuzet csak a mezo megjelenese utan kerheto elo.
        input.post { inputManager?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT) }
    }

    private fun hideSystemKeyboard() {
        if (!useSystem) return
        inputManager?.hideSoftInputFromWindow(binding.systemInput.windowToken, 0)
    }

    /**
     * A beírt szöveg kiírása.
     *
     * A kurzor egy `|` a szöveg végén — enélkül üres mezőnél semmi nem mutatja,
     * hogy ide fog kerülni a betű. A méret a hosszal csökken, hogy a hosszú
     * üzenet is elférjen.
     */
    private fun renderText() {
        binding.preview.setTextSize(
            TypedValue.COMPLEX_UNIT_SP,
            Keyboard.displayTextSizeSp(text.length).toFloat(),
        )
        if (text.isEmpty()) {
            binding.preview.setText(R.string.keyboard_empty_hint)
            binding.preview.setTextColor(color(R.color.text_secondary))
        } else {
            binding.preview.text = getString(R.string.keyboard_cursor, text)
            binding.preview.setTextColor(color(R.color.text_primary))
        }
        // A hosszu szoveg vegen mindig a kurzor latszik, kulonben a nagyi a
        // sajat mondata ele ir tovabb, es nem erti, hova tunt a szoveg.
        binding.previewScroll.post { binding.previewScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun color(res: Int) = ContextCompat.getColor(requireContext(), res)

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (useSystem) _binding?.let { text = it.systemInput.text?.toString().orEmpty() }
        outState.putString(STATE_TEXT, text)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val RESULT_TEXT = "text"

        private const val ARG_REQUEST = "request"
        private const val ARG_TITLE = "title"
        private const val ARG_INITIAL = "initial"
        private const val ARG_LAYOUT = "layout"
        private const val ARG_MAX = "max"
        private const val ARG_SYSTEM = "system"
        private const val STATE_TEXT = "beirt"

        fun newInstance(
            requestKey: String,
            title: String,
            initial: String,
            layout: Keyboard.Layout,
            maxLength: Int,
            systemKeyboard: Boolean = false,
        ) = TextInputFragment().apply {
            arguments = bundleOf(
                ARG_REQUEST to requestKey,
                ARG_TITLE to title,
                ARG_INITIAL to initial,
                ARG_LAYOUT to layout.name,
                ARG_MAX to maxLength,
                ARG_SYSTEM to systemKeyboard,
            )
        }
    }
}
