package hu.steintyqsou.grannylauncher.core

import hu.steintyqsou.grannylauncher.core.Onboarding.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTest {

    @Test
    fun `a nyelvvalasztassal kezdodik es a kesz lepessel zarul`() {
        assertEquals(Step.LANGUAGE, Onboarding.STEPS.first())
        assertEquals(Step.DONE, Onboarding.STEPS.last())
        assertEquals(1, Onboarding.position(Step.LANGUAGE))
    }

    @Test
    fun `kotelezo lepesen csak beallitva lehet tovabblepni`() {
        for (step in listOf(Step.LANGUAGE, Step.PIN)) {
            assertFalse(step.name, Onboarding.canContinue(step, done = false))
            assertTrue(step.name, Onboarding.canContinue(step, done = true))
        }
    }

    @Test
    fun `a kihagyhato lepesek beallitas nelkul is tovabbengednek`() {
        // Az engedelyes lepeseken soha nem ragadhat be: van telefon, ahol valami nem adhato meg.
        for (step in listOf(Step.PERMISSIONS, Step.HOME, Step.DIALER, Step.SMS, Step.GUARD, Step.BATTERY, Step.SOS)) {
            assertTrue(step.name, Onboarding.canContinue(step, done = false))
        }
    }

    @Test
    fun `lepkedes elore es hatra, a szeleken nincs tovabb`() {
        assertEquals(Step.WELCOME, Onboarding.next(Step.LANGUAGE))
        assertNull(Onboarding.next(Step.DONE))
        assertNull(Onboarding.previous(Step.LANGUAGE))
        assertEquals(Step.ADMIN_INFO, Onboarding.previous(Step.DONE))
    }

    @Test
    fun `a mentett lepes visszaolvasva, ismeretlenre az elejerol`() {
        assertEquals(Step.GUARD, Onboarding.restore("GUARD"))
        assertEquals(Step.LANGUAGE, Onboarding.restore(""))
        assertEquals(Step.LANGUAGE, Onboarding.restore("NINCS_ILYEN"))
    }
}
