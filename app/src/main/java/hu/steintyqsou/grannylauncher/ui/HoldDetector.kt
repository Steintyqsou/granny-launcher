package hu.steintyqsou.grannylauncher.ui

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View

/**
 * Tetszőleges hosszúságú nyomva tartás. Az Android saját long click-je fix
 * ~500 ms; itt viszont két külön dolog kell:
 *  - a rejtett admin-belépéshez 3 másodperc, hogy véletlenül soha ne induljon el;
 *  - a „hosszú gombnyomás mód"-hoz a felhasználó által állított idő.
 */
object HoldDetector {

    /** [onHold] akkor fut le, ha az ujj [holdMillis] ideig a nézeten marad. */
    fun attach(view: View, holdMillis: Long, onHold: () -> Unit) {
        val handler = Handler(Looper.getMainLooper())
        var fired = false

        val fire = Runnable {
            fired = true
            view.isPressed = false
            onHold()
        }

        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    fired = false
                    v.isPressed = true
                    handler.postDelayed(fire, holdMillis)
                }
                MotionEvent.ACTION_MOVE -> {
                    // Az ujj elcsuszasa megszakitja: gorgetes kozben nem szabad
                    // veletlenul hivast inditani.
                    if (!inside(v, event)) {
                        handler.removeCallbacks(fire)
                        v.isPressed = false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(fire)
                    v.isPressed = false
                    if (!fired && event.actionMasked == MotionEvent.ACTION_UP) v.performClick()
                }
            }
            true
        }
    }

    private fun inside(view: View, event: MotionEvent): Boolean =
        event.x >= 0 && event.y >= 0 && event.x <= view.width && event.y <= view.height
}
