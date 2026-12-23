package hu.steintyqsou.grannylauncher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.ScrollView

/**
 * Gördülő panel, aminek az UJJAL HÚZÁSA kikapcsolható.
 *
 * A programozott görgetés (`scrollBy`, `smoothScrollBy`) ilyenkor is működik —
 * pont ez a lényeg: a nyilak továbbra is visznek, csak a véletlen húzás nem
 * mozdítja el a képet a nagyi alatt.
 */
class LockableScrollView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ScrollView(context, attrs, defStyleAttr) {

    var userScrollEnabled: Boolean = true

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean =
        userScrollEnabled && super.onInterceptTouchEvent(ev)

    // A saját érintéskezelést is le kell tiltani, nem csak az elfogást:
    // különben a panel üres helyre nyomva továbbra is húzható maradna.
    override fun onTouchEvent(ev: MotionEvent): Boolean =
        userScrollEnabled && super.onTouchEvent(ev)
}
