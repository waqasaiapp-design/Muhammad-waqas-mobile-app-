package com.example.security

import android.content.Context
import android.content.pm.PackageManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

data class BiometricCapabilityStatus(
    val strongEnrolled: Boolean,
    val weakOrFaceEnrolled: Boolean,
    val hasFingerprintHardware: Boolean,
    val hasFaceHardware: Boolean,
    val hardwareStatusMessage: String
) {
    val anyBiometricEnrolled: Boolean
        get() = strongEnrolled || weakOrFaceEnrolled
}

/**
 * Integrates strictly with Android BiometricPrompt / BiometricManager.
 * Never stores biometric templates and never fakes camera-based face detection.
 */
object BiometricAuthHelper {

    fun inspectCapabilities(context: Context): BiometricCapabilityStatus {
        return runCatching {
            val manager = BiometricManager.from(context)
            val strongResult = manager.canAuthenticate(BIOMETRIC_STRONG)
            val weakResult = manager.canAuthenticate(BIOMETRIC_WEAK)
            val pm = context.packageManager
            val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
            val hasFace = pm.hasSystemFeature(PackageManager.FEATURE_FACE)

            val message = when {
                strongResult == BiometricManager.BIOMETRIC_SUCCESS ->
                    "Class 3 Strong Biometric enrolled and ready"
                weakResult == BiometricManager.BIOMETRIC_SUCCESS ->
                    "Class 2 Biometric (Face / Unlock) enrolled and ready"
                strongResult == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
                    weakResult == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "Biometric hardware detected, but no fingerprint or face is enrolled in Android Settings"
                strongResult == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
                    weakResult == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    "No biometric sensor hardware detected on this device"
                else ->
                    "Biometric sensor currently unavailable (status code: $strongResult)"
            }

            BiometricCapabilityStatus(
                strongEnrolled = strongResult == BiometricManager.BIOMETRIC_SUCCESS,
                weakOrFaceEnrolled = weakResult == BiometricManager.BIOMETRIC_SUCCESS,
                hasFingerprintHardware = hasFingerprint,
                hasFaceHardware = hasFace,
                hardwareStatusMessage = message
            )
        }.getOrElse {
            BiometricCapabilityStatus(
                strongEnrolled = false,
                weakOrFaceEnrolled = false,
                hasFingerprintHardware = false,
                hasFaceHardware = false,
                hardwareStatusMessage = "Biometric check unavailable on this device"
            )
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        allowWeakBiometric: Boolean = true,
        onSuccess: () -> Unit,
        onFallbackToPin: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onFallbackToPin()
                } else {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                // BiometricPrompt keeps the system dialog open for retry automatically
            }
        }

        val authenticators = if (allowWeakBiometric) {
            BIOMETRIC_STRONG or BIOMETRIC_WEAK
        } else {
            BIOMETRIC_STRONG
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(authenticators)
            .setConfirmationRequired(false)
            .build()

        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }
}
