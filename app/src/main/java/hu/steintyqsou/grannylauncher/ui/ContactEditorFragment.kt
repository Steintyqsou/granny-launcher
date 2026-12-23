package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Contact
import hu.steintyqsou.grannylauncher.core.ContactMatch
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.PhoneNumbers
import hu.steintyqsou.grannylauncher.databinding.FragmentContactEditorBinding

/**
 * Névjegykezelő, admin módban: új névjegy, vagy egy meglévő név + szám + csillag
 * átírása. A rendszer névjegyzékébe ír, tehát a Névjegyek app is ugyanazt látja.
 *
 * Új névjegynél a NÉV az első: ha az illető már el van mentve, a számát is
 * kitöltjük, és a mentés azt a névjegyet írja át — nem egy másodpéldányt nyit.
 */
class ContactEditorFragment : Fragment() {

    private var _binding: FragmentContactEditorBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    /** A szerkesztett névjegy azonosítója; 0 = új. */
    private var id = 0L
    private var originalNumber = ""
    private var name = ""
    private var number = ""
    private var starred = false
    private var hintRes = R.string.contact_hint_new
    private var saving = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentContactEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())

        val state = savedInstanceState ?: requireArguments()
        id = state.getLong(ARG_ID)
        originalNumber = state.getString(ARG_ORIGINAL).orEmpty()
        name = state.getString(ARG_NAME).orEmpty()
        number = state.getString(ARG_NUMBER).orEmpty()
        starred = state.getBoolean(ARG_STARRED)
        hintRes = state.getInt(ARG_HINT, if (id == 0L) R.string.contact_hint_new else R.string.contact_hint_editing)

        setFragmentResultListener(REQ_NAME) { _, bundle ->
            name = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            onNameTyped()
        }
        setFragmentResultListener(REQ_NUMBER) { _, bundle ->
            number = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            render()
        }

        // A kezelo a gondozoe: sima koppintas, a nagyi nyomvatartas-modjatol fuggetlenul.
        binding.nameField.onPress(PressMode.TAP) { askName() }
        binding.numberField.onPress(PressMode.TAP) { askNumber() }
        binding.favorite.onPress(PressMode.TAP) { starred = !starred; render() }
        binding.cancel.onPress(PressMode.TAP) { close() }
        binding.save.onPress(PressMode.TAP) { save() }

        render()
        // Uj nevjegynel rogton a nev: a kezelo ezert jott ide.
        if (savedInstanceState == null && id == 0L && name.isEmpty()) askName()
    }

    /**
     * A beírt név után: ha már el van mentve, a meglévő névjegyet töltjük be.
     *
     * Csak ÚJ névjegynél. Meglévőnél a név átírása átnevezés ("Danit" →
     * "Juhász Dani"); ott egy véletlen egyezés egy MÁSIK névjegyet nyitna meg.
     */
    private fun onNameTyped() {
        if (id == 0L) {
            val found = ContactMatch.byName(viewModel.contacts.value.orEmpty(), name)
            if (found != null) {
                id = found.id
                originalNumber = found.number
                name = found.name
                number = found.number
                starred = found.starred
                hintRes = R.string.contact_hint_found
            } else {
                hintRes = R.string.contact_hint_unknown
            }
        }
        render()
        if (id == 0L && name.isNotEmpty() && number.isEmpty()) askNumber()
    }

    private fun render() {
        val b = _binding ?: return
        b.title.screenTitle.setText(if (id == 0L) R.string.contact_editor_new else R.string.contact_editor_edit)
        showField(b.nameField, name)
        showField(b.numberField, number)
        b.hint.setText(hintRes)
        b.favorite.text = getString(R.string.contact_favorite).let { if (starred) "★  $it" else "☆  $it" }
        b.favorite.setBackgroundResource(if (starred) R.drawable.bg_tab_on else R.drawable.bg_tab_off)
        b.favorite.setTextColor(color(if (starred) R.color.tab_on_text else R.color.text_soft))
    }

    private fun showField(field: android.widget.TextView, value: String) {
        if (value.isEmpty()) {
            field.setText(R.string.contact_tap_to_type)
            field.setTextColor(color(R.color.text_secondary))
        } else {
            field.text = value
            field.setTextColor(color(R.color.text_primary))
        }
    }

    private fun askName() = host.showTextInput(
        requestKey = REQ_NAME,
        title = getString(R.string.contact_name),
        initial = name,
        layout = Keyboard.Layout.LETTERS,
        maxLength = Keyboard.MAX_NAME,
    )

    private fun askNumber() = host.showTextInput(
        requestKey = REQ_NUMBER,
        title = getString(R.string.contact_number),
        initial = number,
        layout = Keyboard.Layout.PHONE,
        maxLength = Keyboard.MAX_PHONE,
    )

    private fun save() {
        if (saving) return
        when {
            name.isBlank() -> { hintRes = R.string.contact_need_name; render(); return }
            !PhoneNumbers.isDialable(number) -> { hintRes = R.string.contact_need_number; render(); return }
        }
        saving = true
        viewModel.saveContact(id, originalNumber, name, number, starred) { ok ->
            saving = false
            if (ok) {
                close()
            } else if (isAdded) {
                Toast.makeText(requireContext(), R.string.contact_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun close() {
        if (isAdded) host.show(Screen.PHONE)
    }

    private fun color(res: Int) = ContextCompat.getColor(requireContext(), res)

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putAll(state())
    }

    private fun state() = bundleOf(
        ARG_ID to id,
        ARG_ORIGINAL to originalNumber,
        ARG_NAME to name,
        ARG_NUMBER to number,
        ARG_STARRED to starred,
        ARG_HINT to hintRes,
    )

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_ID = "id"
        private const val ARG_ORIGINAL = "eredeti_szam"
        private const val ARG_NAME = "nev"
        private const val ARG_NUMBER = "szam"
        private const val ARG_STARRED = "csillag"
        private const val ARG_HINT = "sugo"

        private const val REQ_NAME = "nevjegy_nev"
        private const val REQ_NUMBER = "nevjegy_szam"

        /** `null`: új névjegy. */
        fun newInstance(contact: Contact?) = ContactEditorFragment().apply {
            arguments = bundleOf(
                ARG_ID to (contact?.id ?: 0L),
                ARG_ORIGINAL to contact?.number.orEmpty(),
                ARG_NAME to contact?.name.orEmpty(),
                ARG_NUMBER to contact?.number.orEmpty(),
                ARG_STARRED to (contact?.starred ?: false),
            )
        }
    }
}
