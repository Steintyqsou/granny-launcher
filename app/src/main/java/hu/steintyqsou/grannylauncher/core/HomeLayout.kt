package hu.steintyqsou.grannylauncher.core

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * A kezdőlap csempéi — a gondozó állítja össze admin módban.
 *
 * A nagyi szemszögéből ez a lényeg: óriási, egyszínű gombok, egy oldalon
 * legfeljebb [HomeLayout.MAX_ROWS] sor, soronként legfeljebb kettő. Húzni,
 * lapozni ujjal NEM kell: ha több csempe van, mint ami egy oldalra fér, két nagy
 * nyíl gomb lapoz. A szerkesztés (sorrend, szín, felirat, méret, törlés) csak
 * PIN után érhető el, hogy remegő kézzel se lehessen véletlenül elrontani.
 */
enum class TileKind {
    SOS,
    PHONE,
    MESSAGES,
    CAMERA,
    GALLERY,
    FLASH,

    /** Egy fehérlistára tett alkalmazás. Ami csempén van, az automatikusan engedélyezett. */
    APP,

    /** Gyorshívó: egy névjegy egy gombnyomásra (a hívás-késleltetés erre is vonatkozik). */
    CALL_CONTACT,
}

enum class TileWidth { FULL, HALF }

/**
 * Szűk, erős kontrasztú paletta. Szándékosan nincs szabad színválasztó: a
 * gyengén látó szemnek a „majdnem ugyanolyan kék" két gomb egy gomb.
 */
enum class TileColor { RED, GREEN, BLUE, AMBER, PURPLE, TEAL, GRAY }

data class HomeTile(
    val id: String,
    val kind: TileKind,
    val width: TileWidth = TileWidth.FULL,
    val color: TileColor = defaultColor(kind),
    /** Üresen a fajta saját felirata (Telefon, Üzenetek…) vagy az app neve jelenik meg. */
    val label: String = "",
    val packageName: String = "",
    val activityName: String = "",
    val number: String = "",
) {
    /**
     * Elvégezhető-e? Hiányos csempét nem mentünk: a gomb ott lenne, a nagyi
     * megnyomná, és nem történne semmi — ennél rosszabb nincs.
     */
    val isComplete: Boolean
        get() = when (kind) {
            TileKind.APP -> packageName.isNotBlank()
            TileKind.CALL_CONTACT -> number.isNotBlank()
            else -> true
        }

    companion object {
        fun defaultColor(kind: TileKind): TileColor = when (kind) {
            TileKind.SOS -> TileColor.RED
            TileKind.PHONE -> TileColor.GREEN
            TileKind.MESSAGES -> TileColor.BLUE
            TileKind.CAMERA -> TileColor.AMBER
            TileKind.GALLERY -> TileColor.PURPLE
            TileKind.FLASH -> TileColor.GRAY
            TileKind.APP -> TileColor.TEAL
            TileKind.CALL_CONTACT -> TileColor.GREEN
        }

        /** Ezekből egy kezdőlapon egy is elég — kettő csak összezavarna. */
        val SINGLETONS: Set<TileKind> = setOf(
            TileKind.SOS, TileKind.PHONE, TileKind.MESSAGES,
            TileKind.CAMERA, TileKind.GALLERY, TileKind.FLASH,
        )
    }
}

data class HomeLayout(
    val tiles: List<HomeTile>,
    val rowsPerPage: Int = DEFAULT_ROWS,
) {
    companion object {
        const val MIN_ROWS = 2
        const val MAX_ROWS = 4
        const val DEFAULT_ROWS = 3
    }
}

object HomeLayouts {

    /**
     * Az alap kezdőlap: Segítség, Telefon, Üzenetek. A Kamerát a bemutató
     * kínálja fel (az SOS mellé, fél szélességben), később pedig bármikor
     * felvehető, mint bármelyik másik csempe.
     */
    val DEFAULT = HomeLayout(
        listOf(
            HomeTile("sos", TileKind.SOS, TileWidth.HALF),
            HomeTile("phone", TileKind.PHONE),
            HomeTile("messages", TileKind.MESSAGES),
        ),
    )

    /** Ami ténylegesen kirajzolódik: a hiányos csempék kimaradnak. */
    fun visible(layout: HomeLayout): List<HomeTile> = layout.tiles.filter { it.isComplete }

    /** Van-e Kamera csempe. */
    fun hasCamera(layout: HomeLayout): Boolean = layout.tiles.any { it.kind == TileKind.CAMERA }

    /**
     * Kamera csempe az SOS mellé (fél szélességben), ha még nincs. A bemutató
     * így mutatja meg, és a gondozó dönti el, maradjon-e.
     */
    fun withCamera(layout: HomeLayout): HomeLayout {
        if (hasCamera(layout)) return layout
        val camera = HomeTile("camera", TileKind.CAMERA, TileWidth.HALF)
        val sos = layout.tiles.indexOfFirst { it.kind == TileKind.SOS }
        val tiles = layout.tiles.toMutableList()
        tiles.add(if (sos >= 0) sos + 1 else 0, camera)
        return layout.copy(tiles = tiles)
    }

    fun withoutCamera(layout: HomeLayout): HomeLayout =
        layout.copy(tiles = layout.tiles.filterNot { it.kind == TileKind.CAMERA })

    /**
     * Sorokba tördelés. A teljes széles csempe egymaga egy sor; két egymást
     * követő fél csempe egy sor. Párja nélküli fél csempe a teljes sort kapja —
     * egy üres fél sor a nagyinak egy gomb, ami „nem működik".
     */
    fun rows(tiles: List<HomeTile>): List<List<HomeTile>> {
        val out = mutableListOf<List<HomeTile>>()
        var i = 0
        while (i < tiles.size) {
            val t = tiles[i]
            val next = tiles.getOrNull(i + 1)
            if (t.width == TileWidth.HALF && next?.width == TileWidth.HALF) {
                out += listOf(t, next)
                i += 2
            } else {
                out += listOf(t)
                i += 1
            }
        }
        return out
    }

    /** Oldalakra bontás. Üres kezdőlapnál is van egy (üres) oldal, hogy a lapozás ne törjön. */
    fun pages(rows: List<List<HomeTile>>, rowsPerPage: Int): List<List<List<HomeTile>>> {
        val n = rowsPerPage.coerceIn(HomeLayout.MIN_ROWS, HomeLayout.MAX_ROWS)
        if (rows.isEmpty()) return listOf(emptyList())
        return rows.chunked(n)
    }

    /** A lapozás határai: a túlfutó oldalszámot visszahúzzuk, nem dobunk kivételt. */
    fun clampPage(page: Int, pageCount: Int): Int = page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))

    fun move(layout: HomeLayout, from: Int, to: Int): HomeLayout {
        val list = layout.tiles.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return layout
        val t = list.removeAt(from)
        list.add(to, t)
        return layout.copy(tiles = list)
    }

    fun remove(layout: HomeLayout, id: String): HomeLayout =
        layout.copy(tiles = layout.tiles.filterNot { it.id == id })

    /**
     * Csempe frissítése vagy felvétele. Hiányos csempét nem veszünk fel, és az
     * egyszeri fajtákból (SOS, Telefon…) nem lesz második.
     */
    fun upsert(layout: HomeLayout, tile: HomeTile): HomeLayout {
        if (!tile.isComplete) return layout
        val idx = layout.tiles.indexOfFirst { it.id == tile.id }
        if (idx >= 0) {
            return layout.copy(tiles = layout.tiles.toMutableList().also { it[idx] = tile })
        }
        if (tile.kind in HomeTile.SINGLETONS && layout.tiles.any { it.kind == tile.kind }) return layout
        return layout.copy(tiles = layout.tiles + tile)
    }

    /** Mely egyszeri fajták vehetők még fel (a hozzáadás menühöz). */
    fun missingSingletons(layout: HomeLayout): List<TileKind> =
        TileKind.values().filter { it in HomeTile.SINGLETONS && layout.tiles.none { t -> t.kind == it } }

    /** A csempéken lévő alkalmazások csomagjai — ezek automatikusan engedélyezettek. */
    fun appPackages(layout: HomeLayout): Set<String> =
        layout.tiles.filter { it.kind == TileKind.APP && it.packageName.isNotBlank() }
            .map { it.packageName }.toSet()

    /** Új, ütközésmentes azonosító. */
    fun newId(layout: HomeLayout, prefix: String): String {
        val used = layout.tiles.map { it.id }.toSet()
        var n = 1
        while ("$prefix$n" in used) n++
        return "$prefix$n"
    }

    // --- tárolás ------------------------------------------------------------

    fun toJson(layout: HomeLayout): String {
        val arr = JSONArray()
        layout.tiles.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("kind", t.kind.name)
                    .put("width", t.width.name)
                    .put("color", t.color.name)
                    .put("label", t.label)
                    .put("pkg", t.packageName)
                    .put("act", t.activityName)
                    .put("number", t.number),
            )
        }
        return JSONObject().put("v", 1).put("rows", layout.rowsPerPage).put("tiles", arr).toString()
    }

    /**
     * Visszaolvasás. Sérült tárolt alaknál az ALAP kezdőlap jön, nem üres
     * képernyő: üres kezdőlapon a nagyi még segítséget sem tudna hívni.
     * Az ismeretlen fajtájú csempe (egy újabb verzióból) kimarad, a többi megmarad.
     */
    fun fromJson(raw: String?): HomeLayout {
        if (raw.isNullOrBlank()) return DEFAULT
        return try {
            val root = JSONObject(raw)
            val arr = root.getJSONArray("tiles")
            val tiles = mutableListOf<HomeTile>()
            val ids = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kind = enumOrNull<TileKind>(o.optString("kind")) ?: continue
                val id = o.optString("id").ifBlank { "t$i" }
                if (!ids.add(id)) continue
                val tile = HomeTile(
                    id = id,
                    kind = kind,
                    width = enumOrNull<TileWidth>(o.optString("width")) ?: TileWidth.FULL,
                    color = enumOrNull<TileColor>(o.optString("color")) ?: HomeTile.defaultColor(kind),
                    label = o.optString("label"),
                    packageName = o.optString("pkg"),
                    activityName = o.optString("act"),
                    number = o.optString("number"),
                )
                if (tile.isComplete) tiles += tile
            }
            HomeLayout(
                tiles = tiles,
                rowsPerPage = root.optInt("rows", HomeLayout.DEFAULT_ROWS)
                    .coerceIn(HomeLayout.MIN_ROWS, HomeLayout.MAX_ROWS),
            )
        } catch (e: JSONException) {
            DEFAULT
        }
    }

    private inline fun <reified T : Enum<T>> enumOrNull(name: String): T? =
        enumValues<T>().firstOrNull { it.name == name }
}
