package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioTest {

    private val forras = "192.168.4.1"

    // ---- a hid csomagjai ----

    @Test
    fun `a hid rf csomagjabol kod lesz`() {
        val uzenet = RadioPacketParser.parse(
            """{"type":"rf","seq":12,"code":1234567,"bits":24,"protocol":1,"pulse":320,"uptime":98765}""",
            receivedAtMs = 1_000L,
            source = forras,
        )
        assertTrue(uzenet is RadioMessage.Code)
        val csomag = (uzenet as RadioMessage.Code).packet
        assertEquals(1234567L, csomag.code)
        assertEquals(24, csomag.bits)
        assertEquals(1, csomag.protocol)
        assertEquals(1_000L, csomag.receivedAtMs)
        assertEquals(forras, csomag.source)
    }

    @Test
    fun `az eletjel felismerheto`() {
        val uzenet = RadioPacketParser.parse(
            """{"type":"hb","seq":13,"uptime":100000,"clients":1,"rx":12}""",
            2_000L,
            forras,
        )
        assertTrue(uzenet is RadioMessage.Heartbeat)
        assertEquals(100000L, (uzenet as RadioMessage.Heartbeat).uptimeMs)
    }

    @Test
    fun `a szemet csomag nem kod`() {
        // A portra barki kuldhet barmit, aki ugyanazon a wifin van. Egy hibas
        // csomag NEM indithat hivast.
        for (szemet in listOf(
            "",
            "   ",
            "nem json",
            "{",
            "{}",
            """{"type":"rf"}""",
            """{"type":"ismeretlen","code":5}""",
            """{"type":"rf","code":0,"bits":24}""",
            """{"type":"rf","code":-5,"bits":24}""",
            """{"type":"rf","code":5,"bits":0}""",
            """{"type":"rf","code":5,"bits":65}""",
            """{"type":"rf","code":5,"bits":24,"protocol":0}""",
        )) {
            assertNull("ezt el kellett volna dobni: $szemet", RadioPacketParser.parse(szemet, 0, forras))
        }
    }

    // ---- hozzarendelesek ----

    @Test
    fun `a hozzarendeles korbejar a tarolason`() {
        val eredeti = listOf(
            RemoteBinding(111L, RemoteAction(RemoteActionKind.SPEED_DIAL, number = "+36301234567", name = "Kata")),
            RemoteBinding(222L, RemoteAction(RemoteActionKind.SOS)),
            RemoteBinding(333L, RemoteAction(RemoteActionKind.ANSWER)),
        )
        assertEquals(eredeti, RemoteBindings.decode(RemoteBindings.encode(eredeti)))
    }

    @Test
    fun `az SMS szovege tullel minden elvalaszto karaktert`() {
        // Ez a nema hiba, ami miatt JSON a tarolas: egy "|" vagy ";" a
        // szovegben ketteva vagna a sort, es a gomb MAS szamra kuldene.
        val vad = RemoteBinding(
            444L,
            RemoteAction(
                RemoteActionKind.SMS,
                numbers = listOf("+36301234567"),
                name = "Kata",
                text = "Jol vagyok | ; \" \n masodik sor",
            ),
        )
        val vissza = RemoteBindings.decode(RemoteBindings.encode(listOf(vad)))
        assertEquals(listOf(vad), vissza)
        assertEquals("Jol vagyok | ; \" \n masodik sor", vissza.first().action.text)
    }

    @Test
    fun `a serult bejegyzes nem viszi el a tobbit`() {
        val tarolt = """[{"code":0,"kind":"SOS"},{"code":5,"kind":"NINCS_ILYEN"},{"code":7,"kind":"SOS"}]"""
        val vissza = RemoteBindings.decode(tarolt)
        assertEquals(1, vissza.size)
        assertEquals(7L, vissza.first().code)
    }

    @Test
    fun `a hianyos muvelet nem kerul vissza`() {
        // Szam nelkuli gyorshivo: a gomb letezne, es nem csinalna semmit.
        val tarolt = """[{"code":9,"kind":"SPEED_DIAL","number":""}]"""
        assertTrue(RemoteBindings.decode(tarolt).isEmpty())
    }

    @Test
    fun `az ertelmetlen tarolt szovegbol ures lista lesz`() {
        assertTrue(RemoteBindings.decode(null).isEmpty())
        assertTrue(RemoteBindings.decode("").isEmpty())
        assertTrue(RemoteBindings.decode("nem json").isEmpty())
    }

    @Test
    fun `egy kodhoz egy muvelet tartozik`() {
        var lista = listOf(RemoteBinding(1L, RemoteAction(RemoteActionKind.SOS)))
        lista = RemoteBindings.upsert(lista, RemoteBinding(1L, RemoteAction(RemoteActionKind.ANSWER)))
        assertEquals(1, lista.size)
        assertEquals(RemoteActionKind.ANSWER, lista.first().action.kind)
    }

    @Test
    fun `a keresés es a torles kodra megy`() {
        val lista = listOf(
            RemoteBinding(1L, RemoteAction(RemoteActionKind.SOS)),
            RemoteBinding(2L, RemoteAction(RemoteActionKind.HANGUP)),
        )
        assertEquals(RemoteActionKind.HANGUP, RemoteBindings.find(lista, 2L)?.action?.kind)
        assertNull(RemoteBindings.find(lista, 3L))
        assertEquals(listOf(lista[0]), RemoteBindings.remove(lista, 2L))
    }

    @Test
    fun `a hianyos muvelet nem teljes`() {
        assertFalse(RemoteAction(RemoteActionKind.SPEED_DIAL).isComplete)
        assertFalse(RemoteAction(RemoteActionKind.SMS, numbers = listOf("+36301234567")).isComplete)
        assertFalse(RemoteAction(RemoteActionKind.SMS, text = "szia").isComplete)
        assertTrue(RemoteAction(RemoteActionKind.SMS, numbers = listOf("+36301234567"), text = "szia").isComplete)
        assertTrue(RemoteAction(RemoteActionKind.SMS, telegramChats = listOf("123"), text = "szia").isComplete)
        assertTrue(RemoteAction(RemoteActionKind.SMS, mqtt = true, text = "szia").isComplete)
        assertFalse(RemoteAction(RemoteActionKind.OPEN_APP).isComplete)
        assertTrue(RemoteAction(RemoteActionKind.OPEN_APP, packageName = "com.whatsapp").isComplete)
        assertTrue(RemoteAction(RemoteActionKind.SOS).isComplete)
        assertTrue(RemoteAction(RemoteActionKind.ANSWER).isComplete)
    }

    // ---- ismetles-fek ----

    @Test
    fun `ugyanaz a gomb egyszer cselekszik`() {
        // Egy gombnyomas 5-20 azonos csomagot szul. Fek nelkul ot hivas lenne.
        val fek = RadioDispatcher()
        assertTrue(fek.shouldAct(100L, nowMs = 0))
        assertFalse(fek.shouldAct(100L, nowMs = 200))
        assertFalse(fek.shouldAct(100L, nowMs = 4_999))
        assertTrue(fek.shouldAct(100L, nowMs = 5_000))
    }

    @Test
    fun `MASIK gombot nem fekez`() {
        // Ez a lenyeg: a "Felvesz" utan a "Lerak" azonnal jon. Globalis fekkel
        // a bontas nemán elmaradna, es a nagyi nem tudna letenni a telefont.
        val fek = RadioDispatcher()
        assertTrue(fek.shouldAct(100L, nowMs = 0))
        assertTrue(fek.shouldAct(200L, nowMs = 100))
        assertTrue(fek.shouldAct(300L, nowMs = 200))
    }

    // ---- mikor figyeljunk ----

    @Test
    fun `kikapcsolt hidnal nem figyelunk`() {
        // Egy soha nem hasznalt radio kulonben ebren tartana a wifit, es egy
        // allando ertesitest ultetne a telefonra, ok nelkul.
        assertFalse(RadioPolicy.shouldListen(enabled = false, learning = false))
    }

    @Test
    fun `a tanulo kepernyo akkor is figyel, ha meg nincs gomb`() {
        // Enelkul az ELSO gombot soha nem lehetne betanitani.
        assertTrue(RadioPolicy.shouldListen(enabled = false, learning = true))
    }

    @Test
    fun `bekapcsolt hidnal gomb nelkul is figyelunk`() {
        // Igy latszik a felso savban, ha a hid eltunt.
        assertTrue(RadioPolicy.shouldListen(enabled = true, learning = false))
    }

    // ---- kihangositas ----

    @Test
    fun `a radios hivas es fogadas MINDIG kihangosit`() {
        // A gombot akkor nyomjak meg, amikor a telefon nincs kezben. Kihangositas
        // nelkul a hivas letrejon, es a masik fel hiaba beszel - ez a hiba nem
        // latszik, csak annyi, hogy "nem hallottuk egymast".
        assertTrue(RemoteSpeaker.required(RemoteActionKind.SPEED_DIAL))
        assertTrue(RemoteSpeaker.required(RemoteActionKind.ANSWER))
        assertTrue(RemoteSpeaker.required(RemoteActionKind.SOS))
    }

    @Test
    fun `az SMS es a bontas nem hangosit ki`() {
        // Az SMS-nek nincs hangja; a bontas utan pedig nincs mit kihangositani -
        // a bekapcsolva felejtett hangszoro a kovetkezo hivasba is beleszolna.
        assertFalse(RemoteSpeaker.required(RemoteActionKind.SMS))
        assertFalse(RemoteSpeaker.required(RemoteActionKind.HANGUP))
    }

    @Test
    fun `minden muveletfajtara van dontes`() {
        for (fajta in RemoteActionKind.values()) {
            RemoteSpeaker.required(fajta)
        }
    }
}

class RemoteMessageTest {

    @Test
    fun `uzenet tobb cimzettel es csatornaval megmarad`() {
        val b = RemoteBinding(
            9L,
            RemoteAction(
                RemoteActionKind.SMS,
                text = "Jol vagyok",
                numbers = listOf("+36301111111", "+36302222222"),
                telegramChats = listOf("123", "-456"),
                mqtt = true,
            ),
        )
        assertEquals(listOf(b), RemoteBindings.decode(RemoteBindings.encode(listOf(b))))
    }

    @Test
    fun `regi egycimzettes SMS mentes atjon`() {
        val regi = """[{"code":5,"kind":"SMS","number":"+36301234567","name":"Kata","text":"szia"}]"""
        val a = RemoteBindings.decode(regi).single().action
        assertEquals(listOf("+36301234567"), a.numbers)
        assertTrue(a.isComplete)
    }

    @Test
    fun `app megnyitas mentve, es az orzo engedi az appjat`() {
        val b = RemoteBinding(7L, RemoteAction(RemoteActionKind.OPEN_APP, name = "WhatsApp", packageName = "com.whatsapp", activityName = "com.whatsapp.Main"))
        val vissza = RemoteBindings.decode(RemoteBindings.encode(listOf(b)))
        assertEquals(listOf(b), vissza)
        assertEquals(setOf("com.whatsapp"), RemoteBindings.appPackages(vissza))
        assertFalse(RemoteSpeaker.required(RemoteActionKind.OPEN_APP))
    }
}
