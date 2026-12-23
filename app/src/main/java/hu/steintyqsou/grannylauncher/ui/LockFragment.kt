package hu.steintyqsou.grannylauncher.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import hu.steintyqsou.grannylauncher.core.LockCorner
import hu.steintyqsou.grannylauncher.core.LockSequence
import hu.steintyqsou.grannylauncher.databinding.FragmentLockBinding

/**
 * Zárképernyő: fekete kép, három sarokban 1 → 2 → 3.
 *
 * A megnyomott sarok eltűnik. Rossz sorrendnél az egész visszaáll — a döntést a
 * [LockSequence] hozza, hogy eszköz nélkül is mérhető legyen.
 *
 * Középen az óra és az akku töltöttsége látszik — a nagyi ezért is veszi
 * kézbe a telefont, és így nem kell feloldania hozzá.
 *
 * Bejövő hívásnál ez a képernyő nem jelenik meg: csengéskor a nagyinak nem egy
 * kirakóst kell megoldania, hanem fel kell vennie a telefont.
 */
class LockFragment : Fragment() {

    private var _binding: FragmentLockBinding? = null
    private val binding get() = _binding!!

    private val host get() = requireActivity() as MainActivity
    private var state = LockSequence.State()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentLockBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Ora es akku: ez a kepernyo fogadja a nagyit, amikor felveszi a
        // telefont - ket dolog, amit ilyenkor tudni akar.
        StatusBarBinder.bind(
            binding.lockClock,
            binding.lockBattery,
            viewLifecycleOwner,
            requireContext(),
        )
        for ((corner, target) in corners()) {
            target.text = LockSequence.labelOf(corner).toString()
            // A zarkepernyon a koppintas is eleg: hosszu gombnyomas modban a
            // felebredes harom masodperc lenne sarkonkent.
            target.setOnClickListener { onCornerPressed(corner) }
        }
        render()
    }

    private fun corners(): List<Pair<LockCorner, TextView>> = listOf(
        LockCorner.BOTTOM_LEFT to binding.cornerBottomLeft,
        LockCorner.BOTTOM_RIGHT to binding.cornerBottomRight,
        LockCorner.TOP_RIGHT to binding.cornerTopRight,
    )

    private fun onCornerPressed(corner: LockCorner) {
        state = LockSequence.press(state, corner)
        if (state.unlocked) host.onUnlocked() else render()
    }

    /**
     * A sorrend visszaállítása az 1 → 2 → 3 elejére.
     *
     * Elalváskor hívjuk. Enélkül a félbehagyott zár úgy ébred, ahogy hagyták:
     * ha valaki megnyomta az 1-est, majd a telefon elaludt, felébredéskor már
     * csak a 2 és a 3 látszik — a zár egy lépéssel közelebb van a nyitáshoz,
     * és a nagyi is csak annyit lát, hogy „hiányzik egy szám".
     */
    fun resetSequence() {
        state = LockSequence.State()
        if (_binding != null) render()
    }

    private fun render() {
        for ((corner, target) in corners()) {
            target.visibility = if (state.isVisible(corner)) View.VISIBLE else View.INVISIBLE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
