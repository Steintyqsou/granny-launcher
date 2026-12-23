package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageGridTest {

    @Test
    fun `a tesztkeszuleken harom oszlop fer el`() {
        // ~411 dp szeles, a gorgeto nyilak es a margok utan ~300 dp marad.
        assertEquals(3, ImageGrid.columns(300))
    }

    @Test
    fun `keskeny kepernyon kevesebb oszlop, hogy a kep lathato maradjon`() {
        assertEquals(2, ImageGrid.columns(220))
        assertEquals(1, ImageGrid.columns(120))
    }

    @Test
    fun `szeles kepernyon sem tobb haromnal, es nulla sosem`() {
        assertEquals(3, ImageGrid.columns(900))
        assertEquals(1, ImageGrid.columns(0))
    }
}
