package hu.steintyqsou.grannylauncher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.HomeTile
import hu.steintyqsou.grannylauncher.core.TileColor
import hu.steintyqsou.grannylauncher.core.TileKind
import hu.steintyqsou.grannylauncher.guard.AppAccess

/**
 * A csempék megjelenése. Ugyanaz a nyelv, mint az eredeti három gombé:
 * sötét, telített alap, vastag színes keret, élénk kör az ikonnal. Fekete
 * háttéren gyengénlátó szemmel is egyértelmű, hol kezdődik és hol végződik egy
 * gomb.
 */
object TileStyle {

    /** Élénk szín: keret és ikon-kör. */
    fun accent(color: TileColor): Int = when (color) {
        TileColor.RED -> 0xFFFF4B3E.toInt()
        TileColor.GREEN -> 0xFF2FBE5F.toInt()
        TileColor.BLUE -> 0xFF4D9DFF.toInt()
        TileColor.AMBER -> 0xFFFFB43A.toInt()
        TileColor.PURPLE -> 0xFFB57BFF.toInt()
        TileColor.TEAL -> 0xFF22C7B8.toInt()
        TileColor.GRAY -> 0xFFB8C0C6.toInt()
    }

    /** Sötét alap a gomb belsejében. */
    fun base(color: TileColor): Int = when (color) {
        TileColor.RED -> 0xFF2A0D0D.toInt()
        TileColor.GREEN -> 0xFF0F2418.toInt()
        TileColor.BLUE -> 0xFF101C2E.toInt()
        TileColor.AMBER -> 0xFF2A1E08.toInt()
        TileColor.PURPLE -> 0xFF1F1230.toInt()
        TileColor.TEAL -> 0xFF082624.toInt()
        TileColor.GRAY -> 0xFF1C2023.toInt()
    }

    fun colorName(context: Context, color: TileColor): String = context.getString(
        when (color) {
            TileColor.RED -> R.string.color_red
            TileColor.GREEN -> R.string.color_green
            TileColor.BLUE -> R.string.color_blue
            TileColor.AMBER -> R.string.color_amber
            TileColor.PURPLE -> R.string.color_purple
            TileColor.TEAL -> R.string.color_teal
            TileColor.GRAY -> R.string.color_gray
        }
    )

    fun background(context: Context, color: TileColor): Drawable {
        val d = context.resources.displayMetrics.density
        val shape = GradientDrawable().apply {
            cornerRadius = context.resources.getDimension(R.dimen.home_button_radius)
            setColor(base(color))
            setStroke((3 * d).toInt(), accent(color))
        }
        return RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape, null)
    }

    fun circle(color: TileColor): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(accent(color))
    }

    /** A felirat: a gondozó saját szövege, ha adott meg, különben a fajta / az app neve. */
    fun label(context: Context, tile: HomeTile, sosName: String? = null): String {
        if (tile.label.isNotBlank()) return tile.label
        return when (tile.kind) {
            TileKind.SOS -> context.getString(R.string.home_sos)
            TileKind.PHONE -> context.getString(R.string.home_phone)
            TileKind.MESSAGES -> context.getString(R.string.home_messages)
            TileKind.CAMERA -> context.getString(R.string.home_camera)
            TileKind.GALLERY -> context.getString(R.string.home_gallery)
            TileKind.FLASH -> context.getString(R.string.home_flash)
            TileKind.APP -> AppAccess.label(context, tile.packageName) ?: tile.packageName
            TileKind.CALL_CONTACT -> tile.number
        }
    }

    /** A fajtához tartozó ikon (APP-nál és SOS-nál nincs: ott az app ikonja / az „SOS" felirat). */
    fun iconRes(kind: TileKind): Int? = when (kind) {
        TileKind.PHONE, TileKind.CALL_CONTACT -> R.drawable.ic_phone
        TileKind.MESSAGES -> R.drawable.ic_message
        TileKind.CAMERA, TileKind.GALLERY -> R.drawable.ic_camera
        TileKind.FLASH -> R.drawable.ic_flash
        TileKind.SOS, TileKind.APP -> null
    }

    /** Sötét ikon a világos körön — mint az eredeti gomboknál. */
    const val ON_ACCENT = Color.BLACK
}
