package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.setFragmentResultListener
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.AppLanguage
import hu.steintyqsou.grannylauncher.core.Keyboard
import hu.steintyqsou.grannylauncher.core.LockState
import hu.steintyqsou.grannylauncher.core.Onboarding
import hu.steintyqsou.grannylauncher.core.Onboarding.Step
import hu.steintyqsou.grannylauncher.core.PhoneNumbers
import hu.steintyqsou.grannylauncher.databinding.FragmentOnboardingBinding
import hu.steintyqsou.grannylauncher.radio.BatteryOptimization
import hu.steintyqsou.grannylauncher.sms.DefaultSms
import hu.steintyqsou.grannylauncher.telephony.DefaultDialer

/**
 * A telepítés utáni bevezető. A gondozó lépésenként végigmegy rajta: nyelv,
 * PIN, engedélyek, szerepek, őrző, SOS-szám — mielőtt odaadja a telefont.
 *
 * Amíg tart, az őrző szünetel (beállító mód): a lépések a rendszer
 * beállításait nyitják meg, amiket a védett mód különben azonnal kidobna. A
 * lépés minden visszatéréskor újra megnézi, mi van már beállítva — a rendszer
 * párbeszédeinek nincs megbízható visszajelzése, az állapot viszont kiolvasható.
 */
class OnboardingFragment : Fragment() {

    private var _binding: FragmentOnboardingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: LauncherViewModel by activityViewModels()
    private val host get() = requireActivity() as MainActivity

    private var step = Step.LANGUAGE

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentOnboardingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        step = Onboarding.restore(host.preferences.onboardingStep)

        // A bevezeto a gondozoe: sima koppintas.
        binding.action.onPress(PressMode.TAP) { act() }
        binding.previous.onPress(PressMode.TAP) { Onboarding.previous(step)?.let(::goTo) }
        binding.next.onPress(PressMode.TAP) { forward() }

        setFragmentResultListener(REQ_SOS) { _, bundle ->
            val number = bundle.getString(TextInputFragment.RESULT_TEXT).orEmpty().trim()
            if (PhoneNumbers.isDialable(number)) viewModel.updateSettings { it.copy(sosNumber = number) }
            render()
        }
    }

    override fun onResume() {
        super.onResume()
        // Beallito mod: az orzo szunetel, a rendszer beallitasai megnyilhatnak.
        host.setSetupMode(true)
        render()
    }

    private fun goTo(target: Step) {
        step = target
        host.preferences.onboardingStep = target.name
        render()
    }

    private fun forward() {
        if (!Onboarding.canContinue(step, isDone(step))) return
        val next = Onboarding.next(step)
        if (next == null) {
            // A bevezeto utan a kotelezo bemutato jon - kihagyni nem lehet.
            host.finishOnboarding()
            host.startTour()
        } else {
            goTo(next)
        }
    }

    /** Be van-e már állítva — a rendszerből kiolvasva, nem abból, hogy megnyomták-e a gombot. */
    private fun isDone(s: Step): Boolean {
        val context = requireContext()
        return when (s) {
            Step.LANGUAGE -> host.preferences.language.isNotBlank()
            Step.WELCOME, Step.ADMIN_INFO, Step.DONE -> true
            Step.PIN -> host.preferences.hasPin
            Step.PERMISSIONS -> host.missingPermissions().isEmpty()
            Step.HOME -> host.lock.isDefaultHome()
            Step.DIALER -> DefaultDialer.isDefault(context)
            Step.SMS -> DefaultSms.isDefault(context)
            Step.GUARD -> host.lock.state == LockState.LOCKED
            Step.BATTERY -> BatteryOptimization.isExempt(context)
            Step.SOS -> (viewModel.settings.value ?: host.preferences.read()).sosUsable
        }
    }

    private fun act() {
        val activity = requireActivity()
        when (step) {
            Step.LANGUAGE, Step.WELCOME, Step.ADMIN_INFO -> Unit
            Step.PIN -> host.showPin()
            Step.PERMISSIONS -> host.requestMissingPermissions()
            Step.HOME -> host.lock.openHomeSettings()
            Step.DIALER -> DefaultDialer.requestRole(activity)
            Step.SMS -> DefaultSms.requestRole(activity)
            Step.GUARD -> host.lock.openGuardSettings()
            Step.BATTERY -> runCatching { startActivity(BatteryOptimization.requestIntent(activity)) }
            Step.SOS -> host.showTextInput(
                requestKey = REQ_SOS,
                title = getString(R.string.settings_sos_number),
                initial = host.preferences.read().sosNumber,
                layout = Keyboard.Layout.PHONE,
                maxLength = Keyboard.MAX_PHONE,
            )
            Step.DONE -> Unit
        }
        render()
    }

    private fun render() {
        val b = _binding ?: return
        val texts = TEXTS.getValue(step)
        val done = isDone(step)

        b.progress.text = getString(
            R.string.onboarding_progress, Onboarding.position(step), Onboarding.STEPS.size,
        )
        b.stepTitle.setText(texts.title)
        b.stepBody.setText(texts.body)

        b.languages.visibility = if (step == Step.LANGUAGE) View.VISIBLE else View.GONE
        if (step == Step.LANGUAGE) renderLanguages()

        // Allapot: csak ott, ahol van mit beallitani.
        val hasState = step !in setOf(Step.WELCOME, Step.ADMIN_INFO, Step.DONE)
        // A kilepes modja abraval: a telefon, rajta az ora, korulotte a nyomva tartas.
        b.illustration.visibility = if (step == Step.ADMIN_INFO) View.VISIBLE else View.GONE
        b.status.visibility = if (hasState) View.VISIBLE else View.GONE
        b.status.setText(
            when {
                done -> R.string.onboarding_status_done
                step.required -> R.string.onboarding_status_missing
                else -> R.string.onboarding_status_optional
            }
        )
        b.status.setTextColor(requireContext().getColor(if (done) R.color.phone else R.color.sos_soft))

        val action = texts.action
        b.action.visibility = if (action != null) View.VISIBLE else View.GONE
        if (action != null) b.action.setText(action)

        b.previous.visibility = if (Onboarding.previous(step) != null) View.VISIBLE else View.INVISIBLE
        val canGo = Onboarding.canContinue(step, done)
        b.next.setText(
            when {
                step == Step.DONE -> R.string.onboarding_tour_action
                !done && !step.required -> R.string.onboarding_skip
                else -> R.string.onboarding_next
            }
        )
        b.next.alpha = if (canGo) 1f else 0.35f
    }

    private fun renderLanguages() {
        val box = binding.languages
        box.removeAllViews()
        val chosen = host.preferences.language
        for (lang in AppLanguage.SELECTABLE) {
            val button = layoutInflater.inflate(R.layout.item_choice, box, false) as TextView
            button.text = lang.nativeName
            // Egy-egy nyelv egy nagy, teljes szelessegu gomb.
            val density = resources.displayMetrics.density
            button.layoutParams = android.widget.LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (84 * density).toInt(),
            ).apply { bottomMargin = (12 * density).toInt() }
            button.gravity = android.view.Gravity.CENTER
            button.textSize = 28f
            val selected = lang.code == chosen
            button.setBackgroundResource(if (selected) R.drawable.bg_choice_on else R.drawable.bg_choice_off)
            button.onPress(PressMode.TAP) { chooseLanguage(lang) }
            box.addView(button)
        }
    }

    /**
     * Nyelvváltás: a felület szövegeit az AppCompat cseréli (a képernyő
     * újraépül), a kódban előálló szövegek a mentett kódból jönnek.
     */
    private fun chooseLanguage(lang: AppLanguage) {
        host.preferences.language = lang.code
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang.code))
        render()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private data class Texts(val title: Int, val body: Int, val action: Int?)

    private companion object {
        const val REQ_SOS = "bevezeto_sos"

        val TEXTS = mapOf(
            Step.LANGUAGE to Texts(R.string.onboarding_language_title, R.string.onboarding_language_body, null),
            Step.WELCOME to Texts(R.string.onboarding_welcome_title, R.string.onboarding_welcome_body, null),
            Step.PIN to Texts(R.string.onboarding_pin_title, R.string.onboarding_pin_body, R.string.onboarding_pin_action),
            Step.PERMISSIONS to Texts(
                R.string.onboarding_permissions_title, R.string.onboarding_permissions_body,
                R.string.onboarding_permissions_action,
            ),
            Step.HOME to Texts(R.string.onboarding_home_title, R.string.onboarding_home_body, R.string.onboarding_home_action),
            Step.DIALER to Texts(
                R.string.onboarding_dialer_title, R.string.onboarding_dialer_body, R.string.onboarding_dialer_action,
            ),
            Step.SMS to Texts(R.string.onboarding_sms_title, R.string.onboarding_sms_body, R.string.onboarding_sms_action),
            Step.GUARD to Texts(
                R.string.onboarding_guard_title, R.string.onboarding_guard_body, R.string.onboarding_guard_action,
            ),
            Step.BATTERY to Texts(
                R.string.onboarding_battery_title, R.string.onboarding_battery_body, R.string.onboarding_battery_action,
            ),
            Step.SOS to Texts(R.string.onboarding_sos_title, R.string.onboarding_sos_body, R.string.onboarding_sos_action),
            Step.ADMIN_INFO to Texts(R.string.onboarding_admin_title, R.string.onboarding_admin_body, null),
            Step.DONE to Texts(R.string.onboarding_done_title, R.string.onboarding_done_body, null),
        )
    }
}
