package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.AutoAnswerCandidates
import hu.steintyqsou.grannylauncher.core.LauncherSettings
import hu.steintyqsou.grannylauncher.databinding.FragmentSettingsBinding

/** Kinek a hívását vegye fel magától a telefon. Kedvencenként kapcsolható. */
class AutoAnswerFragment : Fragment() {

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
        binding.title.screenTitle.setText(R.string.settings_auto_answer)
        arrows = ScrollArrows(
            binding.arrows.scrollUp,
            binding.arrows.scrollDown,
            binding.arrows.root,
        )
        arrows.bindTo(binding.scroller, viewModel.settings.value?.fingerScrollEnabled ?: true)
        StatusBarBinder.bind(binding.statusBar, viewLifecycleOwner, requireContext())
        binding.hint.visibility = View.VISIBLE
        binding.hint.text = getString(
            R.string.settings_auto_answer_hint,
            LauncherSettings.DEFAULT_COUNTDOWN,
        )
        binding.back.root.onPress(host.pressMode) { host.goBack(Screen.AUTO_ANSWER.backTarget()) }

        viewModel.settings.observe(viewLifecycleOwner) { render() }
        viewModel.favorites.observe(viewLifecycleOwner) { render() }
        viewModel.contacts.observe(viewLifecycleOwner) { render() }
    }

    private fun render() {
        val settings = viewModel.settings.value ?: LauncherSettings()
        val people = AutoAnswerCandidates.of(
            favorites = viewModel.favorites.value.orEmpty(),
            contacts = viewModel.contacts.value.orEmpty(),
        )

        binding.items.bindSettings(
            rows = people.map { contact ->
                SettingRow.Toggle(
                    title = contact.name,
                    subtitle = contact.number,
                    on = settings.autoAnswers(contact.name),
                    onToggle = {
                        viewModel.updateSettings { current ->
                            val names = current.autoAnswerNames.toMutableSet()
                            if (!names.remove(contact.name)) names.add(contact.name)
                            current.copy(autoAnswerNames = names)
                        }
                    },
                )
            },
            mode = host.pressMode,
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
