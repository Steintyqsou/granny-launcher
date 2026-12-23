package hu.steintyqsou.grannylauncher.ui

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import hu.steintyqsou.grannylauncher.core.SignalLevel

/**
 * Térerő: négy növekvő pálcika. A fokozatnál magasabbak halványak — így
 * látszik, mennyi hiányzik, nem csak az, mennyi van.
 */
class SignalBarsDrawable(private val color: Int) : Drawable() {

    var bars: Int = 0
        set(value) {
            field = SignalLevel.clamp(value)
            invalidateSelf()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val count = SignalLevel.MAX
        val gap = b.width() * 0.08f
        val barW = (b.width() - gap * (count - 1)) / count
        val radius = barW * 0.25f
        for (i in 0 until count) {
            val height = b.height() * (i + 1) / count.toFloat()
            val left = b.left + i * (barW + gap)
            paint.color = color
            paint.alpha = if (i < bars) 255 else DIM_ALPHA
            canvas.drawRoundRect(RectF(left, b.bottom - height, left + barW, b.bottom.toFloat()), radius, radius, paint)
        }
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/**
 * Wi-Fi: a pont és három ív, alulról felfelé. A fokozat szerint világítanak;
 * 0–1-nél csak a pont — a kapcsolat megvan, de a jel alig.
 */
class WifiDrawable(private val color: Int) : Drawable() {

    var bars: Int = 0
        set(value) {
            field = SignalLevel.clamp(value)
            invalidateSelf()
        }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cx = b.exactCenterX()
        val bottom = b.bottom - b.height() * 0.08f
        val stroke = b.width() * 0.11f
        paint.strokeWidth = stroke
        paint.color = color
        dot.color = color

        // A pont mindig vilagit: a kapcsolat el.
        canvas.drawCircle(cx, bottom - stroke * 0.6f, stroke * 0.75f, dot)

        // Harom iv: a 2-es fokozat gyujtja az elsot, a 4-es mindharmat.
        val lit = bars - 1
        for (i in 1..3) {
            // A 90 fokos iv szelessege 1,41 x sugar: a legnagyobb (0,7) epp kifer.
            val r = b.height() * (0.1f + 0.2f * i)
            paint.alpha = if (i <= lit) 255 else DIM_ALPHA
            val oval = RectF(cx - r, bottom - r, cx + r, bottom + r)
            canvas.drawArc(oval, 225f, 90f, false, paint)
        }
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** A ki nem töltött fokozat halványsága: látszik, de nem téveszthető össze. */
private const val DIM_ALPHA = 70
