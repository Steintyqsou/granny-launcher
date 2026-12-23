package hu.steintyqsou.grannylauncher.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import hu.steintyqsou.grannylauncher.R

/**
 * A bemutató rétege: elsötétíti a képernyőt, a bemutatott gomb körül lyukat
 * hagy és sárga kerettel kiemeli, mellette egy szövegbuborék két gombbal.
 *
 * A lyukon át csak a kipróbálós lépéseken lehet nyomni; máshol a réteg minden
 * érintést elnyel — a bemutató alatt a gondozó ne kerüljön véletlenül máshová.
 */
@SuppressLint("ViewConstructor")
class TourOverlay(
    context: Context,
    private val onPrimary: () -> Unit,
    private val onSecondary: () -> Unit,
    /** Koppintás a kiemelt (kipróbálható) gombra — az érintés közben átmegy hozzá. */
    private val onHoleTap: () -> Unit = {},
    /** A jobb felső X: a bemutató bármikor bezárható. */
    private val onClose: () -> Unit = {},
) : FrameLayout(context) {

    private val close: android.widget.ImageButton

    private var hole: RectF? = null
    private var passThrough = false

    private val dim = Paint().apply { color = Color.argb(205, 0, 0, 0) }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5 * resources.displayMetrics.density
        color = ContextCompat.getColor(context, R.color.flash_on)
    }
    private val path = Path()

    private val bubble: LinearLayout
    private val text: TextView
    private val picture: android.widget.ImageView
    private val linkText: TextView
    private val primary: TextView
    private val secondary: TextView

    init {
        setWillNotDraw(false)
        val d = resources.displayMetrics.density
        bubble = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_input)
            setPadding((18 * d).toInt(), (16 * d).toInt(), (18 * d).toInt(), (16 * d).toInt())
        }
        text = TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            textSize = 22f
            setLineSpacing(0f, 1.25f)
        }
        val buttons = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        secondary = button(R.drawable.bg_tab_off, R.color.text_soft).apply { setOnClickListener { onSecondary() } }
        primary = button(R.drawable.bg_tab_on, R.color.tab_on_text).apply { setOnClickListener { onPrimary() } }
        buttons.addView(secondary, LinearLayout.LayoutParams(0, (64 * d).toInt(), 1f).apply {
            marginEnd = (6 * d).toInt()
        })
        buttons.addView(primary, LinearLayout.LayoutParams(0, (64 * d).toInt(), 1f).apply {
            marginStart = (6 * d).toInt()
        })
        // A gyorshivo linkje QR-kodkent: a gondozo a sajat telefonjaval beolvassa.
        picture = android.widget.ImageView(context).apply {
            visibility = GONE
            setBackgroundColor(Color.WHITE)
            val p = (10 * d).toInt()
            setPadding(p, p, p, p)
        }
        // "Tovabbi informacio:" es alatta a link - kozepre igazitva.
        linkText = TextView(context).apply {
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            textSize = 22f
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.25f)
            visibility = GONE
        }
        bubble.addView(text)
        bubble.addView(linkText, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = (14 * d).toInt() })
        bubble.addView(picture, LinearLayout.LayoutParams((180 * d).toInt(), (180 * d).toInt()).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = (12 * d).toInt()
        })
        bubble.addView(buttons, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = (14 * d).toInt() })
        addView(bubble, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            val m = (16 * d).toInt()
            // Felul hely marad az X-nek: a buborek akkor se takarja el, ha fent all.
            setMargins(m, ((CLOSE_DP + 28) * d).toInt(), m, m)
        })
        close = android.widget.ImageButton(context).apply {
            setBackgroundResource(R.drawable.bg_btn_gray)
            setImageResource(R.drawable.ic_close)
            contentDescription = context.getString(R.string.tour_close)
            setOnClickListener { onClose() }
        }
        addView(close, LayoutParams((CLOSE_DP * d).toInt(), (CLOSE_DP * d).toInt()).apply {
            gravity = Gravity.TOP or Gravity.END
            val m = (16 * d).toInt()
            setMargins(m, m, m, m)
        })
    }

    private fun button(background: Int, textColor: Int) = TextView(context).apply {
        setBackgroundResource(background)
        setTextColor(ContextCompat.getColor(context, textColor))
        gravity = Gravity.CENTER
        textSize = 22f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    /**
     * Egy lépés megjelenítése.
     *
     * @param target a kiemelt gomb helye ebben a rétegben; `null`: nincs kiemelés
     */
    fun show(
        target: RectF?,
        message: String,
        primaryLabel: String?,
        secondaryLabel: String?,
        tryIt: Boolean,
        image: android.graphics.Bitmap? = null,
        /** Középre igazított kiegészítés a szöveg alatt (pl. „További információ:” + link). */
        centered: String? = null,
    ) {
        linkText.text = centered.orEmpty()
        linkText.visibility = if (centered != null) VISIBLE else GONE
        picture.setImageBitmap(image)
        picture.visibility = if (image != null) VISIBLE else GONE
        val pad = 8 * resources.displayMetrics.density
        hole = target?.let { RectF(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad) }
        passThrough = tryIt
        text.text = message
        // Ahol nincs mit nyomni (nincs "vege" gomb, vagy a fogaskereket kell
        // megnyomni), a gomb el is tunik - ne legyen mit veletlenul eltalalni.
        primary.text = primaryLabel.orEmpty()
        secondary.text = secondaryLabel.orEmpty()
        primary.visibility = if (primaryLabel != null) VISIBLE else GONE
        secondary.visibility = if (secondaryLabel != null) VISIBLE else GONE
        (primary.parent as android.view.View).visibility =
            if (primaryLabel == null && secondaryLabel == null) GONE else VISIBLE
        // A buborek oda kerul, ahol tobb hely van: a kiemeles ala vagy fole.
        val params = bubble.layoutParams as LayoutParams
        val h = hole
        params.gravity = when {
            h == null -> Gravity.CENTER
            h.centerY() < height / 2f -> Gravity.BOTTOM
            else -> Gravity.TOP
        }
        bubble.layoutParams = params
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        path.reset()
        path.fillType = Path.FillType.EVEN_ODD
        path.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
        val radius = 24 * resources.displayMetrics.density
        hole?.let { path.addRoundRect(it, radius, radius, Path.Direction.CW) }
        canvas.drawPath(path, dim)
        hole?.let { canvas.drawRoundRect(it, radius, radius, ring) }
    }

    /**
     * A buborék gombjai mindig működnek. A lyukon át csak kipróbálós lépésen
     * megy át az érintés (az alatta lévő gombhoz); minden mást elnyelünk.
     */
    @SuppressLint("ClickableViewAccessibility")
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val inBubble = event.x >= bubble.left && event.x <= bubble.right &&
            event.y >= bubble.top && event.y <= bubble.bottom
        val inClose = event.x >= close.left && event.x <= close.right &&
            event.y >= close.top && event.y <= close.bottom
        if (inBubble || inClose) return super.dispatchTouchEvent(event)
        val inHole = hole?.contains(event.x, event.y) == true
        if (passThrough && inHole) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) onHoleTap()
            return false
        }
        return true
    }

    private companion object {
        /** Az X merete (dp): nagy, hogy remego kezzel is eltalalhato legyen. */
        const val CLOSE_DP = 60
    }
}
