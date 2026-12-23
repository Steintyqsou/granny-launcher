package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A szerkeszthető kezdőlap. A néma hibák, amiket ezek fognak:
 * üres kezdőlap sérült mentés után (a nagyi segítséget sem tud hívni),
 * félig üres sor (egy „nem működő" fél gomb), két SOS gomb, elveszett csempe
 * a lapozásnál.
 */
class HomeLayoutTest {

    private fun tile(id: String, width: TileWidth = TileWidth.FULL, kind: TileKind = TileKind.CALL_CONTACT) =
        HomeTile(id, kind, width, number = if (kind == TileKind.CALL_CONTACT) "+3630$id" else "")

    @Test
    fun `az alap kezdolap a harom gomb, kamera nelkul`() {
        val kinds = HomeLayouts.DEFAULT.tiles.map { it.kind }
        assertEquals(listOf(TileKind.SOS, TileKind.PHONE, TileKind.MESSAGES), kinds)
    }

    @Test
    fun `kamera nelkul az SOS egymaga teljes sort kap`() {
        val rows = HomeLayouts.rows(HomeLayouts.visible(HomeLayouts.DEFAULT))
        assertEquals(3, rows.size)
        assertEquals(listOf(TileKind.SOS), rows[0].map { it.kind })
    }

    @Test
    fun `a bemutato kamerája az SOS melle kerul, es levehető`() {
        val vele = HomeLayouts.withCamera(HomeLayouts.DEFAULT)
        val rows = HomeLayouts.rows(HomeLayouts.visible(vele))
        assertEquals(listOf(TileKind.SOS, TileKind.CAMERA), rows[0].map { it.kind })
        assertEquals(vele, HomeLayouts.withCamera(vele))
        assertEquals(HomeLayouts.DEFAULT, HomeLayouts.withoutCamera(vele))
    }

    @Test
    fun `par nelkuli fel csempe nem hagy ures fel sort`() {
        val rows = HomeLayouts.rows(
            listOf(tile("a", TileWidth.HALF), tile("b"), tile("c", TileWidth.HALF), tile("d", TileWidth.HALF), tile("e", TileWidth.HALF)),
        )
        assertEquals(listOf(listOf("a"), listOf("b"), listOf("c", "d"), listOf("e")), rows.map { r -> r.map { it.id } })
    }

    @Test
    fun `a lapozas egy csempet sem veszit el es nem duplaz`() {
        val tiles = (1..11).map { tile("t$it", if (it % 3 == 0) TileWidth.HALF else TileWidth.FULL) }
        val pages = HomeLayouts.pages(HomeLayouts.rows(tiles), 3)
        val ids = pages.flatten().flatten().map { it.id }
        assertEquals(tiles.map { it.id }, ids)
        assertTrue(pages.all { it.size <= 3 })
    }

    @Test
    fun `a sorok szama korlatok koze szorul`() {
        val rows = (1..10).map { listOf(tile("t$it")) }
        assertEquals(5, HomeLayouts.pages(rows, 1).size) // min 2 sor/oldal
        assertEquals(3, HomeLayouts.pages(rows, 99).size) // max 4 sor/oldal
    }

    @Test
    fun `ures kezdolapnal is van egy oldal`() {
        assertEquals(1, HomeLayouts.pages(emptyList(), 3).size)
        assertEquals(0, HomeLayouts.clampPage(5, 1))
        assertEquals(0, HomeLayouts.clampPage(-1, 3))
        assertEquals(2, HomeLayouts.clampPage(9, 3))
    }

    @Test
    fun `az athelyezes sorrendet valt, rossz indexre nem tor`() {
        val l = HomeLayout(listOf(tile("a"), tile("b"), tile("c")))
        assertEquals(listOf("c", "a", "b"), HomeLayouts.move(l, 2, 0).tiles.map { it.id })
        assertEquals(listOf("b", "c", "a"), HomeLayouts.move(l, 0, 2).tiles.map { it.id })
        assertEquals(l, HomeLayouts.move(l, 0, 7))
        assertEquals(l, HomeLayouts.move(l, -1, 0))
    }

    @Test
    fun `egyszeri fajtabol nem lesz masodik`() {
        val l = HomeLayouts.DEFAULT
        val after = HomeLayouts.upsert(l, HomeTile("sos2", TileKind.SOS))
        assertEquals(1, after.tiles.count { it.kind == TileKind.SOS })
        assertFalse(TileKind.SOS in HomeLayouts.missingSingletons(l))
        assertTrue(TileKind.GALLERY in HomeLayouts.missingSingletons(l))
    }

    @Test
    fun `hianyos csempe nem kerul fel`() {
        val l = HomeLayout(emptyList())
        assertEquals(l, HomeLayouts.upsert(l, HomeTile("x", TileKind.APP)))
        assertEquals(l, HomeLayouts.upsert(l, HomeTile("y", TileKind.CALL_CONTACT, number = " ")))
    }

    @Test
    fun `a frissites helyben marad`() {
        val l = HomeLayout(listOf(tile("a"), tile("b"), tile("c")))
        val after = HomeLayouts.upsert(l, l.tiles[1].copy(color = TileColor.PURPLE, label = "Fiam"))
        assertEquals(listOf("a", "b", "c"), after.tiles.map { it.id })
        assertEquals("Fiam", after.tiles[1].label)
        assertEquals(TileColor.PURPLE, after.tiles[1].color)
    }

    @Test
    fun `az uj azonosito nem utkozik`() {
        val l = HomeLayout(listOf(tile("app1"), tile("app2")))
        assertEquals("app3", HomeLayouts.newId(l, "app"))
    }

    @Test
    fun `json oda-vissza ugyanaz`() {
        val l = HomeLayout(
            listOf(
                HomeTile("sos", TileKind.SOS, TileWidth.HALF),
                HomeTile("wa", TileKind.APP, color = TileColor.TEAL, label = "Videó \"hívás\" | ;", packageName = "com.whatsapp", activityName = "com.whatsapp.Main"),
                HomeTile("c", TileKind.CALL_CONTACT, number = "+36301234567", label = "Évi"),
            ),
            rowsPerPage = 4,
        )
        assertEquals(l, HomeLayouts.fromJson(HomeLayouts.toJson(l)))
    }

    @Test
    fun `serult mentesnel az alap kezdolap jon, nem ures`() {
        assertEquals(HomeLayouts.DEFAULT, HomeLayouts.fromJson(null))
        assertEquals(HomeLayouts.DEFAULT, HomeLayouts.fromJson(""))
        assertEquals(HomeLayouts.DEFAULT, HomeLayouts.fromJson("{nem json"))
        assertEquals(HomeLayouts.DEFAULT, HomeLayouts.fromJson("{\"v\":1}"))
    }

    @Test
    fun `ismeretlen fajta kimarad, a tobbi megmarad`() {
        val raw = """{"v":1,"rows":9,"tiles":[
            {"id":"a","kind":"HOLOGRAM"},
            {"id":"b","kind":"PHONE","width":"WIDE","color":"PINK"},
            {"id":"b","kind":"MESSAGES"},
            {"id":"c","kind":"APP","pkg":""}
        ]}"""
        val l = HomeLayouts.fromJson(raw)
        assertEquals(listOf("b"), l.tiles.map { it.id })
        assertEquals(TileWidth.FULL, l.tiles[0].width)
        assertEquals(TileColor.GREEN, l.tiles[0].color)
        assertEquals(HomeLayout.MAX_ROWS, l.rowsPerPage)
    }

    @Test
    fun `a csempek appjai a feherlistara kerulnek`() {
        val l = HomeLayout(
            listOf(
                HomeTile("a", TileKind.APP, packageName = "com.whatsapp"),
                HomeTile("b", TileKind.PHONE),
                HomeTile("c", TileKind.APP, packageName = "org.telegram"),
            ),
        )
        assertEquals(setOf("com.whatsapp", "org.telegram"), HomeLayouts.appPackages(l))
    }
}
