package hu.steintyqsou.grannylauncher.ui

import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs

/**
 * Az ujjal húzás ki- és bekapcsolása bármilyen görgethető nézeten.
 *
 * Kikapcsolva a KOPPINTÁS továbbra is működik — csak a húzás nem görget.
 * Ez a különbség a lényeg: ha az egész érintést elnyelnénk, a listából nem
 * lehetne semmit kiválasztani.
 */
object TouchScroll {

    fun apply(view: View?, enabled: Boolean) {
        when (view) {
            is RecyclerView -> applyToList(view, enabled)
            is LockableScrollView -> view.userScrollEnabled = enabled
            else -> Unit
        }
    }

    private fun applyToList(list: RecyclerView, enabled: Boolean) {
        list.removeOnItemTouchListener(DragBlocker)
        if (!enabled) list.addOnItemTouchListener(DragBlocker)
    }

    /**
     * Elnyeli a húzást, átengedi a koppintást.
     *
     * Az `onInterceptTouchEvent` a RecyclerView SAJÁT görgetés-elfogása ELŐTT
     * fut: ha itt igazat adunk vissza, a lista nem kezd görgetni, és az esemény
     * hozzánk kerül — ahol nem csinálunk vele semmit.
     */
    private object DragBlocker : RecyclerView.OnItemTouchListener {

        private var startX = 0f
        private var startY = 0f
        private var dragging = false

        override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = e.x
                    startY = e.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val slop = ViewConfiguration.get(rv.context).scaledTouchSlop
                    if (abs(e.y - startY) > slop || abs(e.x - startX) > slop) dragging = true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val volt = dragging
                    dragging = false
                    // A hozas vegen is elnyeljuk, ha huzas volt: kulonben a
                    // felengedes kattintaskent sulne el egy olyan elemen, ahova
                    // a felhasznalo epp elhuzta az ujjat.
                    return volt
                }
            }
            return dragging
        }

        override fun onTouchEvent(rv: RecyclerView, e: MotionEvent) = Unit

        override fun onRequestDisallowInterceptTouchEvent(disallow: Boolean) = Unit
    }
}
