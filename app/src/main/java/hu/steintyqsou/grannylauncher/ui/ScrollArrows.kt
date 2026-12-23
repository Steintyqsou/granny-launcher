package hu.steintyqsou.grannylauncher.ui

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.ScrollView
import androidx.recyclerview.widget.RecyclerView
import hu.steintyqsou.grannylauncher.core.ScrollStep

/**
 * A tartalom mellett álló ▲/▼ gombok.
 *
 * Két külön mozgás, mert két külön szándék: egy koppintás csak egy kicsit visz —
 * épp annyit, hogy a következő sor előbukkanjon, és a szem ne veszítse el a
 * helyét. A nyomva tartás folyamatosan gördít.
 *
 * A cél BÁRMILYEN görgethető nézet lehet: lista, gördülő panel, hosszú szöveg.
 * Egy képernyőn egyetlen nyíl-pár van, és mindig ahhoz kötjük, ami épp látszik —
 * így nem lehet olyan görgethető felület, ami mellől hiányoznak a nyilak.
 */
class ScrollArrows(
    private val up: View,
    private val down: View,
    private val container: View,
) {

    private val handler = Handler(Looper.getMainLooper())
    private var target: View? = null

    init {
        attach(up, -1)
        attach(down, +1)
    }

    /**
     * Melyik nézetet görgessék a nyilak. `null`: rejtsd el őket.
     *
     * @param fingerScroll engedélyezett-e az ujjal húzás ezen a nézeten
     */
    fun bindTo(view: View?, fingerScroll: Boolean = true) {
        TouchScroll.apply(view, fingerScroll)
        if (target === view) {
            refresh()
            return
        }
        target = view
        view?.viewTreeObserver?.addOnGlobalLayoutListener { refresh() }
        refresh()
    }

    /**
     * A nyilak csak akkor látszanak, ha van hova görgetni. Üresen csak helyet
     * foglalnának — és a nagyi hiába nyomkodná őket.
     */
    fun refresh() {
        val view = target
        container.visibility =
            if (view != null && view.isShown &&
                (view.canScrollVertically(1) || view.canScrollVertically(-1))
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }
    }

    private fun attach(button: View, direction: Int) {
        var held = false

        val step = object : Runnable {
            override fun run() {
                if (!held) return
                scroll(direction * ScrollStep.HOLD_PX_PER_FRAME, smooth = false)
                handler.postDelayed(this, FRAME_MS)
            }
        }

        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    held = true
                    view.isPressed = true
                    handler.postDelayed(step, ScrollStep.HOLD_DELAY_MS)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val wasHolding = held
                    held = false
                    view.isPressed = false
                    handler.removeCallbacks(step)
                    val pressedMs = event.eventTime - event.downTime
                    if (wasHolding && event.actionMasked == MotionEvent.ACTION_UP &&
                        ScrollStep.stepsOnRelease(pressedMs)
                    ) {
                        // Koppintas: sima, rovid gordules - nem oldalugras.
                        val distance = ScrollStep.tapDistance(target?.height ?: 0)
                        scroll(direction * distance, smooth = true)
                        view.performClick()
                    }
                }
            }
            true
        }
    }

    private fun scroll(dy: Int, smooth: Boolean) {
        when (val view = target ?: return) {
            is RecyclerView -> if (smooth) view.smoothScrollBy(0, dy) else view.scrollBy(0, dy)
            is ScrollView -> if (smooth) view.smoothScrollBy(0, dy) else view.scrollBy(0, dy)
            // Sima nezet (pl. hosszu szoveg egy szerkesztomezoben): csak a nyers
            // gorgetes van, de az is jobb, mint semmi.
            else -> view.scrollBy(0, dy)
        }
        refresh()
    }

    private companion object {
        const val FRAME_MS = 16L
    }
}
