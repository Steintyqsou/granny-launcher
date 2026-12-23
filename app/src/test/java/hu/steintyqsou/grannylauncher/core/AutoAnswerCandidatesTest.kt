package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Az automatikus fogadás listája. A néma hiba: csak az első 8 névjegy (vagy csak
 * a kedvencek) látszott, a többi családtag egyszerűen nem volt a listán.
 */
class AutoAnswerCandidatesTest {

    private fun c(name: String, number: String = "1") = Contact(name, number)

    @Test
    fun `nyolcnal tobb nevjegy is mind latszik`() {
        val mind = (1..30).map { c("Ember $it") }
        assertEquals(30, AutoAnswerCandidates.of(emptyList(), mind).size)
    }

    @Test
    fun `kedvencek mellett is latszik mindenki`() {
        val lista = AutoAnswerCandidates.of(listOf(c("Anya")), listOf(c("Anya"), c("Béla"), c("Cili")))
        assertEquals(listOf("Anya", "Béla", "Cili"), lista.map { it.name })
    }

    @Test
    fun `a kedvencek elol`() {
        val lista = AutoAnswerCandidates.of(listOf(c("Zoli")), listOf(c("Anya"), c("Zoli")))
        assertEquals("Zoli", lista.first().name)
    }

    @Test
    fun `egy nev egyszer - a beallitas nev szerint tarol`() {
        val lista = AutoAnswerCandidates.of(emptyList(), listOf(c("Anya", "1"), c("Anya", "2")))
        assertEquals(1, lista.size)
    }

    @Test
    fun `nev nelkuli nevjegy nem kerul a listara`() {
        assertEquals(0, AutoAnswerCandidates.of(emptyList(), listOf(c(" "))).size)
    }
}
