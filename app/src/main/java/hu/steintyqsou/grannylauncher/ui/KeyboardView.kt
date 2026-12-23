package hu.steintyqsou.grannylauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Keyboard

/**
 * A launcher SAJÁT billentyűzete.
 *
 * Azért saját, mert a rendszeré apró, és koppintásra azonnal ír. A gombok ugyanúgy viselkednek,
 * mint a launcher minden más gombja: nagyok, és a beállított [PressMode]-ot
 * követik — hosszú gombnyomás módban itt is nyomva kell tartani őket.
 *
 * A nézet maga nem tárol szöveget: leütéseket ad ki, a szöveget a képernyő
 * kezeli a [Keyboard] szabályaival.
 */
class KeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private val grid = LinearLayout(context)
    private val actionRow = LinearLayout(context)

    /** Az egyes leütések: a beírandó jel. A szóköz egy sima `" "`. */
    var onKey: (String) -> Unit = {}

    /** Törlés — egy karakter vissza. */
    var onBackspace: () -> Unit = {}

    var pressMode: PressMode = PressMode.TAP

    /** A betusor nyelve (magyarul ekezetes betuk, angolul A-Z). */
    var language: hu.steintyqsou.grannylauncher.core.AppLanguage = hu.steintyqsou.grannylauncher.core.AppLanguage.HU
        set(value) {
            field = value
            rebuild()
        }

    var layoutKind: Keyboard.Layout = Keyboard.Layout.LETTERS
        set(value) {
            field = value
            rebuild()
        }

    /** NAGYBETŰ kapcsoló. A képernyő olvassa ki, amikor betűt ír. */
    var caps: Boolean = false
        private set

    init {
        orientation = VERTICAL
        addView(
            grid,
            LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f),
        )
        actionRow.orientation = HORIZONTAL
        addView(
            actionRow,
            LayoutParams(LayoutParams.MATCH_PARENT, 0, ACTION_ROW_WEIGHT),
        )
        rebuild()
    }

    private fun rebuild() {
        buildKeys()
        buildActions()
    }

    private fun buildKeys() {
        val keys = Keyboard.keys(layoutKind, language)
        val columns = Keyboard.columns(layoutKind)
        val gombok = keys.map { label ->
            newKey(label, R.dimen.keyboard_key_text).apply { onPress(pressMode) { onKey(label) } }
        }
        grid.fillEqualGrid(gombok, columns, MARGIN)
    }

    /**
     * Az alsó sor: váltás, nagybetű, szóköz, törlés.
     *
     * Telefonszámnál a betűkhöz tartozó gombok kimaradnak — betűt tárcsázni
     * úgysem lehet, egy használhatatlan gomb pedig csak elveszi a helyet és a
     * figyelmet.
     */
    private fun buildActions() {
        actionRow.removeAllViews()
        val betuk = Keyboard.canSwitchLayout(layoutKind)

        if (betuk) {
            val valto = newKey(
                context.getString(
                    if (layoutKind == Keyboard.Layout.LETTERS) R.string.keyboard_signs
                    else R.string.keyboard_letters
                ),
                R.dimen.keyboard_action_text,
            )
            valto.onPress(pressMode) { layoutKind = Keyboard.toggled(layoutKind) }
            addAction(valto, weight = 1f)

            val nagy = newKey(context.getString(R.string.keyboard_caps), R.dimen.keyboard_action_text)
            paintCaps(nagy)
            nagy.onPress(pressMode) {
                caps = !caps
                paintCaps(nagy)
            }
            addAction(nagy, weight = 1f)

            val szokoz = newKey(context.getString(R.string.keyboard_space), R.dimen.keyboard_action_text)
            szokoz.onPress(pressMode) { onKey(" ") }
            addAction(szokoz, weight = 2f)
        }

        val torles = newKey(context.getString(R.string.keyboard_backspace), R.dimen.keyboard_key_text)
        torles.onPress(pressMode) { onBackspace() }
        addAction(torles, weight = if (betuk) 1f else 1f)
    }

    /** A NAGYBETŰ gomb be- és kikapcsolt állapota látszik is, nem csak hat. */
    private fun paintCaps(view: TextView) {
        view.setBackgroundResource(if (caps) R.drawable.bg_key_on else R.drawable.bg_key)
        view.setTextColor(
            ContextCompat.getColor(
                context,
                if (caps) R.color.tab_on_text else R.color.text_primary,
            )
        )
    }

    private fun addAction(view: TextView, weight: Float) {
        actionRow.addView(
            view,
            LayoutParams(0, LayoutParams.MATCH_PARENT, weight).apply {
                setMargins(MARGIN, MARGIN, MARGIN, MARGIN)
            },
        )
    }

    private fun newKey(label: String, textSizeRes: Int): TextView {
        val key = LayoutInflater.from(context)
            .inflate(R.layout.item_keyboard_key, this, false) as TextView
        key.text = label
        key.gravity = Gravity.CENTER
        key.setTextSize(
            android.util.TypedValue.COMPLEX_UNIT_PX,
            resources.getDimension(textSizeRes),
        )
        return key
    }

    private companion object {
        const val MARGIN = 5

        /** Az alsó sor egy gombsornyi magas — a rács soraival egyenrangú. */
        const val ACTION_ROW_WEIGHT = 0.16f
    }
}
