package hu.steintyqsou.grannylauncher.ui

import android.annotation.SuppressLint
import android.graphics.Matrix
import android.view.MotionEvent
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.widget.ImageView
import android.widget.SeekBar
import hu.steintyqsou.grannylauncher.core.ZoomPan
import kotlin.math.abs

/**
 * A nézők nagyítása: a csúszka nagyít, az ujj húzása a nagyított képen
 * mozgat. A matematika a [ZoomPan]-ban van; itt csak a bekötés.
 *
 * Egy csúszka, de a cél váltható ([attach]): képnél az `ImageView` mátrixa,
 * videónál a `TextureView` transzformja kapja ugyanazt az elhelyezést.
 *
 * @param onTap koppintás (nem húzás) — a lejátszónál ez indít és állít meg
 */
class ZoomPanController(
    private val slider: SeekBar,
    private val onTap: () -> Unit = {},
) {

    private var target: View? = null
    private var contentW = 0f
    private var contentH = 0f
    private var zoom = ZoomPan.MIN_ZOOM
    private var panX = 0f
    private var panY = 0f
    private var rotation = 0

    private val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> apply() }

    init {
        slider.max = SLIDER_MAX
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                val next = ZoomPan.zoomFromProgress(progress, bar.max)
                panX = ZoomPan.rescalePan(panX, zoom, next)
                panY = ZoomPan.rescalePan(panY, zoom, next)
                zoom = next
                apply()
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
    }

    /**
     * Másik nézet lesz a cél (kép helyett videó, vagy fordítva). A régiről
     * leveszi a figyelőket — különben az a régi méretekkel írná felül a
     * mátrixát minden átrendezésnél.
     */
    fun attach(view: View, width: Int = 0, height: Int = 0) {
        target?.let {
            it.removeOnLayoutChangeListener(layoutListener)
            it.setOnTouchListener(null)
        }
        target = view
        view.addOnLayoutChangeListener(layoutListener)
        attachDrag(view)
        reset(width, height)
    }

    /** Új tartalom: méret megadása, nagyítás vissza 1×-re. */
    fun reset(width: Int, height: Int) {
        contentW = width.toFloat()
        contentH = height.toFloat()
        zoom = ZoomPan.MIN_ZOOM
        panX = 0f
        panY = 0f
        slider.progress = 0
        apply()
    }

    /** Csak a méret frissül (a videó mérete később derül ki), a nagyítás marad. */
    fun setContentSize(width: Int, height: Int) {
        contentW = width.toFloat()
        contentH = height.toFloat()
        apply()
    }

    /**
     * Elforgatás (0 / 90 / 270 fok), ha a telefont fektetve tartják. Az
     * eltolás ilyenkor visszaáll — a régi irányban mért húzás az új
     * helyzetben máshová mutatna.
     */
    fun setRotation(degrees: Int) {
        if (degrees == rotation) return
        rotation = degrees
        panX = 0f
        panY = 0f
        apply()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag(view: View) {
        val slop = ViewConfiguration.get(view.context).scaledTouchSlop
        var lastX = 0f
        var lastY = 0f
        var moved = 0f
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.x; lastY = event.y; moved = 0f
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    moved += abs(dx) + abs(dy)
                    lastX = event.x; lastY = event.y
                    // Az ujjal egyutt mozog a kep: jobbra huzva jobbra.
                    panX += dx
                    panY += dy
                    apply()
                }
                MotionEvent.ACTION_UP -> if (moved < slop) onTap()
            }
            true
        }
    }

    private fun apply() {
        val view = target ?: return
        val w = view.width.toFloat()
        val h = view.height.toFloat()
        if (w <= 0f || h <= 0f || contentW <= 0f || contentH <= 0f) return
        val (x, y) = ZoomPan.clampPan(w, h, contentW, contentH, zoom, panX, panY, rotation)
        panX = x
        panY = y
        val p = ZoomPan.place(w, h, contentW, contentH, zoom, panX, panY, rotation)
        // A tartalom kozepe kerul a helyere: kozepre tolva, elforgatva,
        // nagyitva, majd a nezetben a vegleges helyere.
        fun Matrix.placeContent() {
            postTranslate(-contentW / 2, -contentH / 2)
            postRotate(p.rotation.toFloat())
            postScale(p.scale, p.scale)
            postTranslate(p.centerX, p.centerY)
        }
        when (view) {
            is ImageView -> {
                view.scaleType = ImageView.ScaleType.MATRIX
                view.imageMatrix = Matrix().apply { placeContent() }
            }
            // A TextureView alapbol a teljes nezetre nyujtja a videot: ezt
            // elobb visszacsinaljuk (a video sajat meretere), utana ugyanaz jon.
            is TextureView -> view.setTransform(Matrix().apply {
                postScale(contentW / w, contentH / h)
                placeContent()
            })
        }
    }

    private companion object {
        const val SLIDER_MAX = 100
    }
}
