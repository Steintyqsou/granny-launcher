package hu.steintyqsou.grannylauncher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SignalLevelTest {

    @Test
    fun `wifi fokozatok a jelerossegbol`() {
        assertEquals(4, SignalLevel.wifiLevel(-40))
        assertEquals(4, SignalLevel.wifiLevel(-55))
        assertEquals(3, SignalLevel.wifiLevel(-60))
        assertEquals(2, SignalLevel.wifiLevel(-70))
        assertEquals(1, SignalLevel.wifiLevel(-85))
        assertEquals(0, SignalLevel.wifiLevel(-95))
    }

    @Test
    fun `ervenytelen ertekbol nem lesz teljes jel`() {
        // A rendszer -127-et vagy MIN_VALUE-t ad, ha nem tudja; pozitiv
        // ertek nem letezik. Egyik se mutasson eros jelet.
        assertEquals(0, SignalLevel.wifiLevel(Int.MIN_VALUE))
        assertEquals(0, SignalLevel.wifiLevel(-127))
        assertEquals(0, SignalLevel.wifiLevel(0))
    }

    @Test
    fun `a rendszer szintje 0 es 4 koze szorul`() {
        assertEquals(4, SignalLevel.clamp(5))
        assertEquals(0, SignalLevel.clamp(-1))
        assertEquals(2, SignalLevel.clamp(2))
    }
}
