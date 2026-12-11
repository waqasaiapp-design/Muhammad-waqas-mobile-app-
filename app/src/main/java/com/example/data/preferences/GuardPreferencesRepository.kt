package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.AlarmTone
import com.example.data.local.SecurityMode
import com.example.security.KeystoreCryptoManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.guardDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "waqas_guard_prefs"
)

class GuardPreferencesRepository(
    private val context: Context,
    private val cryptoManager: KeystoreCryptoManager = KeystoreCryptoManager()
) {

    private object Keys {
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val PIN_HASH_ENC = stringPreferencesKey("pin_hash_enc")
        val PIN_SALT_ENC = stringPreferencesKey("pin_salt_enc")
        val RECOVERY_HASH_ENC = stringPreferencesKey("recovery_hash_enc")
        val RECOVERY_SALT_ENC = stringPreferencesKey("recovery_salt_enc")
        val FAILED_ATTEMPTS = intPreferencesKey("failed_attempts")
        val LOCKOUT_UNTIL = longPreferencesKey("lockout_until")
        val ALLOW_PIN = booleanPreferencesKey("allow_pin")
        val ALLOW_FINGERPRINT = booleanPreferencesKey("allow_fingerprint")
        val ALLOW_FACE = booleanPreferencesKey("allow_face")
        val MODE_SCREEN_OFF = booleanPreferencesKey("mode_screen_off")
        val MODE_TABLE_MOTION = booleanPreferencesKey("mode_table_motion")
        val MODE_SMARTWATCH = booleanPreferencesKey("mode_smartwatch")
        val MODE_FACE_VOICE = booleanPreferencesKey("mode_face_voice")
        val SCREEN_OFF_DELAY = intPreferencesKey("screen_off_delay")
        val TRUSTED_WINDOW = intPreferencesKey("trusted_window")
        val TABLE_DELAY = intPreferencesKey("table_delay")
        val MOTION_SENSITIVITY = floatPreferencesKey("motion_sensitivity")
        val WATCH_ADDRESS = stringPreferencesKey("watch_address")
        val WATCH_NAME = stringPreferencesKey("watch_name")
        val WATCH_GRACE_SEC = intPreferencesKey("watch_grace_sec")
        val ALARM_TONE = stringPreferencesKey("alarm_tone")
        val ALARM_VOLUME = intPreferencesKey("alarm_volume")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val FLASHLIGHT_ENABLED = booleanPreferencesKey("flashlight_enabled")
        val AUTO_START_BOOT = booleanPreferencesKey("auto_start_boot")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
    }

    val settingsFlow: Flow<GuardSettings> = context.guardDataStore.data.map { prefs ->
        GuardSettings(
            onboardingComplete = prefs[Keys.ONBOARDING_COMPLETE] ?: false,
            ownerName = prefs[Keys.OWNER_NAME] ?: "",
            pinHashBase64 = prefs[Keys.PIN_HASH_ENC]?.let(cryptoManager::decryptString) ?: "",
            pinSaltBase64 = prefs[Keys.PIN_SALT_ENC]?.let(cryptoManager::decryptString) ?: "",
            recoveryHashBase64 = prefs[Keys.RECOVERY_HASH_ENC]?.let(cryptoManager::decryptString) ?: "",
            recoverySaltBase64 = prefs[Keys.RECOVERY_SALT_ENC]?.let(cryptoManager::decryptString) ?: "",
            failedAuthAttempts = prefs[Keys.FAILED_ATTEMPTS] ?: 0,
            lockoutUntilMillis = prefs[Keys.LOCKOUT_UNTIL] ?: 0L,
            allowPinDisarm = prefs[Keys.ALLOW_PIN] ?: true,
            allowFingerprintDisarm = prefs[Keys.ALLOW_FINGERPRINT] ?: true,
            allowFaceDisarm = prefs[Keys.ALLOW_FACE] ?: true,
            screenOffArmed = prefs[Keys.MODE_SCREEN_OFF] ?: false,
            tableMotionArmed = prefs[Keys.MODE_TABLE_MOTION] ?: false,
            smartwatchArmed = prefs[Keys.MODE_SMARTWATCH] ?: false,
            faceVoiceArmed = prefs[Keys.MODE_FACE_VOICE] ?: false,
            screenOffArmingDelaySec = prefs[Keys.SCREEN_OFF_DELAY] ?: 3,
            trustedScreenOffWindowSec = prefs[Keys.TRUSTED_WINDOW] ?: 15,
            tableArmingDelaySec = prefs[Keys.TABLE_DELAY] ?: 5,
            motionSensitivity = prefs[Keys.MOTION_SENSITIVITY] ?: 0.55f,
            smartwatchAddress = prefs[Keys.WATCH_ADDRESS] ?: "",
            smartwatchName = prefs[Keys.WATCH_NAME] ?: "",
            smartwatchGracePeriodSec = prefs[Keys.WATCH_GRACE_SEC] ?: 10,
            alarmTone = prefs[Keys.ALARM_TONE]?.let {
                runCatching { AlarmTone.valueOf(it) }.getOrDefault(AlarmTone.SIREN_EMERGENCY)
            } ?: AlarmTone.SIREN_EMERGENCY,
            alarmVolumePercent = prefs[Keys.ALARM_VOLUME] ?: 100,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            flashlightEnabled = prefs[Keys.FLASHLIGHT_ENABLED] ?: true,
            autoStartOnBoot = prefs[Keys.AUTO_START_BOOT] ?: false,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en"
        )
    }

    suspend fun saveOwnerAndPin(
        ownerName: String,
        pinHashBase64: String,
        pinSaltBase64: String,
        recoveryHashBase64: String,
        recoverySaltBase64: String
    ) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.OWNER_NAME] = ownerName.trim()
            prefs[Keys.PIN_HASH_ENC] = cryptoManager.encryptString(pinHashBase64)
            prefs[Keys.PIN_SALT_ENC] = cryptoManager.encryptString(pinSaltBase64)
            prefs[Keys.RECOVERY_HASH_ENC] = cryptoManager.encryptString(recoveryHashBase64)
            prefs[Keys.RECOVERY_SALT_ENC] = cryptoManager.encryptString(recoverySaltBase64)
        }
    }

    suspend fun updatePinOnly(pinHashBase64: String, pinSaltBase64: String) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.PIN_HASH_ENC] = cryptoManager.encryptString(pinHashBase64)
            prefs[Keys.PIN_SALT_ENC] = cryptoManager.encryptString(pinSaltBase64)
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun updateOwnerName(ownerName: String) {
        context.guardDataStore.edit { it[Keys.OWNER_NAME] = ownerName.trim() }
    }

    suspend fun completeOnboarding() {
        context.guardDataStore.edit { it[Keys.ONBOARDING_COMPLETE] = true }
    }

    suspend fun recordFailedAttempt(newCount: Int, lockoutUntilMillis: Long) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = newCount
            prefs[Keys.LOCKOUT_UNTIL] = lockoutUntilMillis
        }
    }

    suspend fun resetAuthAttempts() {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.FAILED_ATTEMPTS] = 0
            prefs[Keys.LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setModeArmed(mode: SecurityMode, armed: Boolean) {
        context.guardDataStore.edit { prefs ->
            when (mode) {
                SecurityMode.SCREEN_OFF -> prefs[Keys.MODE_SCREEN_OFF] = armed
                SecurityMode.TABLE_MOTION -> prefs[Keys.MODE_TABLE_MOTION] = armed
                SecurityMode.SMARTWATCH -> prefs[Keys.MODE_SMARTWATCH] = armed
                SecurityMode.FACE_VOICE -> prefs[Keys.MODE_FACE_VOICE] = armed
            }
        }
    }

    suspend fun disarmAllModes() {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.MODE_SCREEN_OFF] = false
            prefs[Keys.MODE_TABLE_MOTION] = false
            prefs[Keys.MODE_SMARTWATCH] = false
            prefs[Keys.MODE_FACE_VOICE] = false
        }
    }

    suspend fun updateScreenOffConfig(delaySec: Int, trustedWindowSec: Int) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.SCREEN_OFF_DELAY] = delaySec
            prefs[Keys.TRUSTED_WINDOW] = trustedWindowSec
        }
    }

    suspend fun updateTableMotionConfig(delaySec: Int, sensitivity: Float) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.TABLE_DELAY] = delaySec
            prefs[Keys.MOTION_SENSITIVITY] = sensitivity.coerceIn(0.1f, 1.0f)
        }
    }

    suspend fun updateSmartwatch(address: String, name: String) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.WATCH_ADDRESS] = address
            prefs[Keys.WATCH_NAME] = name
        }
    }

    suspend fun updateSmartwatchGracePeriod(graceSec: Int) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.WATCH_GRACE_SEC] = graceSec
        }
    }

    suspend fun updateAlarmConfig(
        tone: AlarmTone,
        volumePercent: Int,
        vibrationEnabled: Boolean,
        flashlightEnabled: Boolean
    ) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.ALARM_TONE] = tone.name
            prefs[Keys.ALARM_VOLUME] = volumePercent.coerceIn(20, 100)
            prefs[Keys.VIBRATION_ENABLED] = vibrationEnabled
            prefs[Keys.FLASHLIGHT_ENABLED] = flashlightEnabled
        }
    }

    suspend fun updateAuthMethods(
        allowPin: Boolean,
        allowFingerprint: Boolean,
        allowFace: Boolean
    ) {
        context.guardDataStore.edit { prefs ->
            // PIN fallback is always kept true to prevent lockouts if biometrics fail
            prefs[Keys.ALLOW_PIN] = true
            prefs[Keys.ALLOW_FINGERPRINT] = allowFingerprint
            prefs[Keys.ALLOW_FACE] = allowFace
        }
    }

    suspend fun updateAutoStartOnBoot(enabled: Boolean) {
        context.guardDataStore.edit { it[Keys.AUTO_START_BOOT] = enabled }
    }

    suspend fun updateLanguage(languageCode: String) {
        context.guardDataStore.edit { it[Keys.LANGUAGE_CODE] = languageCode }
    }
}
