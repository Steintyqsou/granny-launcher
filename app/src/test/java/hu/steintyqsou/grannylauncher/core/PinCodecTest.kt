package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * A PBKDF2 kézzel van megírva (a minSdk 23 miatt), tehát bizonyítani kell.
 *
 * Két független horgony:
 *  1. beégetett RFC-stílusú vektor — ez fogja meg, ha a blokkszámláló nem 1-től
 *     indul vagy nem big-endian, mert olyankor a kimenet ugyanolyan hihető hex;
 *  2. a JVM SAJÁT `PBKDF2WithHmacSHA256` implementációja — teljesen külön kód,
 *     és tetszőleges kulcshosszon összeméri, a több blokkos ágat is beleértve.
 */
class PinCodecTest {

    @Test
    fun `pbkdf2 megfelel a beegetett vektornak`() {
        val dk = PinCodec.pbkdf2("password".toCharArray(), "salt".toByteArray(), 1, 32)
        assertEquals(
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            PinCodec.bytesToHex(dk),
        )
    }

    @Test
    fun `pbkdf2 megegyezik a JVM implementaciojaval`() {
        val cases = listOf(
            Triple("password", "salt", 1) to 32,
            Triple("password", "salt", 2) to 32,
            Triple("password", "salt", 4096) to 32,
            // 64 bajt = ket blokk: ez futtatja a blokkszamlalot 2-re is.
            Triple("hosszabb jelszo", "sozas", 1000) to 64,
            // 20 bajt: reszleges blokk, itt derul ki, ha rosszul vag.
            Triple("1234", "abc", 500) to 20,
        )
        for ((input, keyBytes) in cases) {
            val (password, salt, iterations) = input
            val mine = PinCodec.pbkdf2(password.toCharArray(), salt.toByteArray(), iterations, keyBytes)
            val jvm = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(PBEKeySpec(password.toCharArray(), salt.toByteArray(), iterations, keyBytes * 8))
                .encoded
            assertArrayEquals("$password/$salt/$iterations/$keyBytes", jvm, mine)
        }
    }

    @Test
    fun `az ures jelszot mi elutasitjuk, a JVM nem`() {
        // Ezt eredetileg osszemeresnek irtam. A futas mast mutatott, es a merest
        // erdemes rogziteni: a JVM PBKDF2-je az ures jelszot ELFOGADJA es szamol
        // belole kulcsot, a javax.crypto Mac viszont ures kulcsot nem fogad el.
        // Egy PIN-tarhoz az ures PIN sosem ervenyes, ezert szandekosan elterunk -
        // de olvashato uzenettel, nem egy melyrol jovo "Empty key"-jel.
        try {
            PinCodec.pbkdf2(CharArray(0), "salt".toByteArray(), 10, 32)
            throw AssertionError("ures jelszora kivetelt vartunk")
        } catch (expected: IllegalArgumentException) {
            assertTrue(
                "olvashato uzenetet vartunk, kaptuk: ${expected.message}",
                expected.message!!.contains("ures"),
            )
        }

        val jvm = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(CharArray(0), "salt".toByteArray(), 10, 256))
            .encoded
        assertEquals("a JVM tovabbra is szamol ures jelszobol", 32, jvm.size)
    }

    @Test
    fun `ures PIN-re a verify hamisat ad, nem dob`() {
        val stored = PinCodec.hash("2468", iterations = 1000)
        assertFalse(PinCodec.verify("", stored))
        assertFalse(PinCodec.verify("", "barmi"))
        assertFalse(PinCodec.verify("", ""))
    }

    @Test
    fun `ures PIN-t nem lehet beallitani`() {
        try {
            PinCodec.hash("", iterations = 1000)
            throw AssertionError("ures PIN tarolasara kivetelt vartunk")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message!!.contains("ures PIN"))
        }
    }

    @Test
    fun `pbkdf2 elutasitja a nulla vagy negativ parametert`() {
        for (bad in listOf(0, -1)) {
            try {
                PinCodec.pbkdf2("x".toCharArray(), "s".toByteArray(), bad, 32)
                throw AssertionError("iteracio=$bad-nal kivetelt vartunk")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message!!.contains("iteracio"))
            }
            try {
                PinCodec.pbkdf2("x".toCharArray(), "s".toByteArray(), 10, bad)
                throw AssertionError("kulcshossz=$bad-nal kivetelt vartunk")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message!!.contains("kulcshossz"))
            }
        }
    }

    @Test
    fun `hex kodolas megtartja a vezeto nullat es a legfelso bitet`() {
        assertEquals("05", PinCodec.bytesToHex(byteArrayOf(0x05)))
        assertEquals("00", PinCodec.bytesToHex(byteArrayOf(0x00)))
        // Elojel nelkul ebbol "ffffff80" lenne.
        assertEquals("80", PinCodec.bytesToHex(byteArrayOf(0x80.toByte())))
        assertEquals("00ff107f", PinCodec.bytesToHex(byteArrayOf(0x00, 0xFF.toByte(), 0x10, 0x7F)))
    }

    @Test
    fun `hex oda-vissza aszimmetrikus bajtokon`() {
        val sample = byteArrayOf(0x01, 0x02, 0x03, 0x04, 0x80.toByte(), 0x00, 0xFE.toByte())
        assertArrayEquals(sample, PinCodec.hexToBytes(PinCodec.bytesToHex(sample)))
    }

    @Test
    fun `hexToBytes elutasitja a rossz bemenetet`() {
        assertNull("paratlan hossz", PinCodec.hexToBytes("abc"))
        assertNull("nem hex karakter", PinCodec.hexToBytes("zz"))
        assertNull("szokoz", PinCodec.hexToBytes("ab cd"))
        assertNull("negativ jel", PinCodec.hexToBytes("-1"))
    }

    @Test
    fun `hash es verify oda-vissza`() {
        val stored = PinCodec.hash("2468", iterations = 1000)
        assertTrue(PinCodec.verify("2468", stored))
    }

    @Test
    fun `verify elutasitja a rossz PIN-t`() {
        val stored = PinCodec.hash("2468", iterations = 1000)
        assertFalse(PinCodec.verify("2469", stored))
        assertFalse(PinCodec.verify("246", stored))
        assertFalse(PinCodec.verify("24680", stored))
        assertFalse(PinCodec.verify("", stored))
    }

    @Test
    fun `verify elutasitja a serult tarolt alakot`() {
        val stored = PinCodec.hash("2468", iterations = 1000)
        val parts = stored.split('$')
        val rossz = listOf(
            "",
            "2468",
            "pbkdf2\$1000",
            "sha1\$1000\$${parts[2]}\$${parts[3]}",
            "pbkdf2\$nemszam\$${parts[2]}\$${parts[3]}",
            "pbkdf2\$0\$${parts[2]}\$${parts[3]}",
            "pbkdf2\$-5\$${parts[2]}\$${parts[3]}",
            "pbkdf2\$1000\$zz\$${parts[3]}",
            "pbkdf2\$1000\$${parts[2]}\$",
            "pbkdf2\$1000\$\$${parts[3]}",
        )
        for (s in rossz) {
            assertFalse("ezt el kellett volna utasitani: '$s'", PinCodec.verify("2468", s))
        }
    }

    @Test
    fun `megpiszkalt hash mar nem ervenyes`() {
        val stored = PinCodec.hash("2468", iterations = 1000)
        val parts = stored.split('$')
        val elsoJegy = if (parts[3][0] == 'a') 'b' else 'a'
        val hamis = "${parts[0]}\$${parts[1]}\$${parts[2]}\$$elsoJegy${parts[3].substring(1)}"
        assertFalse(PinCodec.verify("2468", hamis))
    }

    @Test
    fun `minden hash sajat sot kap`() {
        val a = PinCodec.hash("2468", iterations = 1000)
        val b = PinCodec.hash("2468", iterations = 1000)
        assertNotEquals("ket hash azonos lett - fix so van a kodban", a, b)
        assertTrue(PinCodec.verify("2468", a))
        assertTrue(PinCodec.verify("2468", b))
    }

    @Test
    fun `az iteracioszam a tarolt alakbol jon vissza`() {
        val stored = PinCodec.hash("2468", iterations = 777)
        assertEquals("777", stored.split('$')[1])
        assertTrue(PinCodec.verify("2468", stored))
    }
}
