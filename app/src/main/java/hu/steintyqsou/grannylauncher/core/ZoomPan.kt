package hu.steintyqsou.grannylauncher.core

import kotlin.math.max
import kotlin.math.min

/**
 * Nagyítás, húzás és elforgatás a képnézőben és a videólejátszóban.
 *
 * A tartalom alapból kitölti a nézetet, amennyire az arány engedi (mint a
 * `fitCenter`). Fektetett telefonnál 90°-kal elfordul — ilyenkor a szélessége
 * és a magassága helyet cserél, és a fekvő kép kitölti a képernyő hosszát.
 * Erre jön a nagyítás a nézet közepe körül, és az eltolás, amit az ujj húz.
 * Az eltolás nem engedi a kép szélét a nézet belsejébe húzni — különben a
 * nagyi a fekete semmibe tolná a képet, és nem találna vissza.
 */
object ZoomPan {

    const val MIN_ZOOM = 1f
    const val MAX_ZOOM = 5f

    /**
     * A tartalom KÖZEPE a nézetben ide kerül, ekkora szorzóval és ennyi fokkal
     * elforgatva (a közepe körül).
     */
    data class Placement(val scale: Float, val centerX: Float, val centerY: Float, val rotation: Int)

    /** A csúszka állása (0..max) → nagyítás (1×..5×). */
    fun zoomFromProgress(progress: Int, max: Int): Float {
        if (max <= 0) return MIN_ZOOM
        val t = progress.coerceIn(0, max).toFloat() / max
        return MIN_ZOOM + (MAX_ZOOM - MIN_ZOOM) * t
    }

    /** A tartalom mérete úgy, ahogy a képernyőn áll (elfordítva cserélődik). */
    fun shownSize(contentW: Float, contentH: Float, rotation: Int): Pair<Float, Float> =
        if (Tilt.isSideways(rotation)) contentH to contentW else contentW to contentH

    /** Ekkora szorzóval fér el a tartalom a nézetben, torzítás nélkül. */
    fun fitScale(viewW: Float, viewH: Float, contentW: Float, contentH: Float, rotation: Int = 0): Float {
        val (w, h) = shownSize(contentW, contentH, rotation)
        return if (w <= 0 || h <= 0) 1f else min(viewW / w, viewH / h)
    }

    /** Az eltolás a megengedett tartományban: a tartalom széle nem jöhet be a nézetbe. */
    fun clampPan(
        viewW: Float, viewH: Float, contentW: Float, contentH: Float,
        zoom: Float, panX: Float, panY: Float, rotation: Int = 0,
    ): Pair<Float, Float> {
        val s = fitScale(viewW, viewH, contentW, contentH, rotation) * zoom
        val (w, h) = shownSize(contentW, contentH, rotation)
        val maxX = max(0f, (w * s - viewW) / 2)
        val maxY = max(0f, (h * s - viewH) / 2)
        // A +0f a -0.0-t teszi nullava: kulonben az egyenloseg-vizsgalat elbukna rajta.
        return panX.coerceIn(-maxX, maxX) + 0f to panY.coerceIn(-maxY, maxY) + 0f
    }

    /** A végső elhelyezés. A pan már a [clampPan] után értendő. */
    fun place(
        viewW: Float, viewH: Float, contentW: Float, contentH: Float,
        zoom: Float, panX: Float, panY: Float, rotation: Int = 0,
    ): Placement = Placement(
        scale = fitScale(viewW, viewH, contentW, contentH, rotation) * zoom,
        centerX = viewW / 2 + panX,
        centerY = viewH / 2 + panY,
        rotation = rotation,
    )

    /**
     * Nagyításkor az eltolás arányosan nő: így a csúszka húzásakor az marad
     * középen, amit a nagyi épp nézett — nem ugrik el a kép.
     */
    fun rescalePan(pan: Float, oldZoom: Float, newZoom: Float): Float =
        if (oldZoom <= 0f) 0f else pan * newZoom / oldZoom
}
