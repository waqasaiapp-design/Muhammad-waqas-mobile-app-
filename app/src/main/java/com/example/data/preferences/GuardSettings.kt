package com.example.data.preferences

import com.example.data.local.AlarmTone

data class GuardSettings(
    val onboardingComplete: Boolean = false,
    val ownerName: String = "",
    val pinHashBase64: String = "",
    val pinSaltBase64: String = "",
    val recoveryHashBase64: String = "",
    val recoverySaltBase64: String = "",
    val failedAuthAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L,
    val allowPinDisarm: Boolean = true,
    val allowFingerprintDisarm: Boolean = true,
    val allowFaceDisarm: Boolean = true,
    val screenOffArmed: Boolean = false,
    val tableMotionArmed: Boolean = false,
    val smartwatchArmed: Boolean = false,
    val faceVoiceArmed: Boolean = false,
    val screenOffArmingDelaySec: Int = 3,
    val trustedScreenOffWindowSec: Int = 15,
    val tableArmingDelaySec: Int = 5,
    val motionSensitivity: Float = 0.55f,
    val smartwatchAddress: String = "",
    val smartwatchName: String = "",
    val smartwatchGracePeriodSec: Int = 10,
    val alarmTone: AlarmTone = AlarmTone.SIREN_EMERGENCY,
    val alarmVolumePercent: Int = 100,
    val vibrationEnabled: Boolean = true,
    val flashlightEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = false,
    val languageCode: String = "en"
) {
    val hasConfiguredPin: Boolean
        get() = pinHashBase64.isNotBlank() && pinSaltBase64.isNotBlank()

    val anyModeArmed: Boolean
        get() = screenOffArmed || tableMotionArmed || smartwatchArmed || faceVoiceArmed

    val activeModesCount: Int
        get() = listOf(screenOffArmed, tableMotionArmed, smartwatchArmed, faceVoiceArmed).count { it }
}
