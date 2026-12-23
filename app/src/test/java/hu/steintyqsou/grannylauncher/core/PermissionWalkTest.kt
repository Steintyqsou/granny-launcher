package hu.steintyqsou.grannylauncher.core

import hu.steintyqsou.grannylauncher.core.PermissionWalk.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PermissionWalkTest {

    @Test
    fun `a hianyzokat sorrendben keri`() {
        val missing = setOf(Step.BATTERY, Step.RUNTIME, Step.GUARD)
        assertEquals(Step.RUNTIME, PermissionWalk.next(missing, emptySet()))
        assertEquals(Step.GUARD, PermissionWalk.next(missing, setOf(Step.RUNTIME)))
        assertEquals(Step.BATTERY, PermissionWalk.next(missing, setOf(Step.RUNTIME, Step.GUARD)))
    }

    @Test
    fun `az elutasitott lepest egy korben nem keri ujra`() {
        // A nema hiba: elutasitas utan a RUNTIME tovabbra is hianyzik, es a
        // parbeszed vegtelen ciklusban jonne fel.
        val missing = setOf(Step.RUNTIME)
        assertNull(PermissionWalk.next(missing, setOf(Step.RUNTIME)))
    }

    @Test
    fun `ami megvan, azt kihagyja`() {
        assertEquals(Step.DIALER, PermissionWalk.next(setOf(Step.DIALER), emptySet()))
        assertNull(PermissionWalk.next(emptySet(), emptySet()))
    }
}
