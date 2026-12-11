package com.example

import com.example.data.preferences.GuardSettings
import com.example.security.PinSecurityManager
import com.example.service.MotionMonitorController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityLogicUnitTest {

    @Test
    fun `pin format validation enforces 4 to 8 digits`() {
        assertFalse(PinSecurityManager.isValidPinFormat("123"))
        assertTrue(PinSecurityManager.isValidPinFormat("1234"))
        assertTrue(PinSecurityManager.isValidPinFormat("12345678"))
        assertFalse(PinSecurityManager.isValidPinFormat("123456789"))
        assertFalse(PinSecurityManager.isValidPinFormat("12a4"))
    }

    @Test
    fun `pbkdf2 pin hashing generates unique salts and verifies accurately`() {
        val pin = "592841"
        val first = PinSecurityManager.hashSecret(pin)
        val second = PinSecurityManager.hashSecret(pin)

        assertNotEquals(first.saltBase64, second.saltBase64)
        assertNotEquals(first.hashBase64, second.hashBase64)
        assertTrue(PinSecurityManager.verifySecret(pin, first.hashBase64, first.saltBase64))
        assertTrue(PinSecurityManager.verifySecret(pin, second.hashBase64, second.saltBase64))
        assertFalse(PinSecurityManager.verifySecret("111111", first.hashBase64, first.saltBase64))
    }

    @Test
    fun `recovery code generates 12 alphanumeric chars and normalizes cleanly`() {
        val code = PinSecurityManager.generateRecoveryCode()
        val normalized = PinSecurityManager.normalizeRecoveryCode(code)
        assertEquals(12, normalized.length)

        val hashed = PinSecurityManager.hashSecret(normalized)
        assertTrue(
            PinSecurityManager.verifySecret(
                PinSecurityManager.normalizeRecoveryCode(" ${code.lowercase()} "),
                hashed.hashBase64,
                hashed.saltBase64
            )
        )
    }

    @Test
    fun `lockout duration escalates after max attempts`() {
        assertEquals(0L, PinSecurityManager.calculateLockoutDurationMs(4))
        assertEquals(30_000L, PinSecurityManager.calculateLockoutDurationMs(5))
        assertEquals(60_000L, PinSecurityManager.calculateLockoutDurationMs(6))
        assertEquals(120_000L, PinSecurityManager.calculateLockoutDurationMs(8))
    }

    @Test
    fun `motion sensitivity maps monotonically to accelerometer threshold`() {
        val low = MotionMonitorController.thresholdForSensitivity(0.1f)
        val mid = MotionMonitorController.thresholdForSensitivity(0.55f)
        val high = MotionMonitorController.thresholdForSensitivity(1.0f)
        assertTrue(low > mid && mid > high)
    }

    @Test
    fun `guard settings mode counts reflect armed modes accurately`() {
        val disarmed = GuardSettings()
        assertFalse(disarmed.anyModeArmed)
        assertEquals(0, disarmed.activeModesCount)

        val twoArmed = disarmed.copy(screenOffArmed = true, tableMotionArmed = true)
        assertTrue(twoArmed.anyModeArmed)
        assertEquals(2, twoArmed.activeModesCount)
    }
}
