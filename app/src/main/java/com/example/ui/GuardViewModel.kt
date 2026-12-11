package com.example.ui

import android.app.Application
import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WaqasGuardApplication
import com.example.data.local.AlarmTone
import com.example.data.local.SecurityEventEntity
import com.example.data.local.SecurityEventType
import com.example.data.local.SecurityMode
import com.example.data.preferences.GuardSettings
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricCapabilityStatus
import com.example.security.PinSecurityManager
import com.example.service.AlarmService
import com.example.service.BleConnectionState
import com.example.service.BleWatchDevice
import com.example.service.GuardRuntimeState
import com.example.service.SecurityMonitorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class HistoryFilter {
    ALL,
    SCREEN_LOCK,
    MOVEMENT,
    SMARTWATCH,
    ALARMS
}

sealed interface AuthVerificationResult {
    data object Success : AuthVerificationResult
    data class InvalidPin(val remainingAttempts: Int) : AuthVerificationResult
    data class LockedOut(val remainingSeconds: Long) : AuthVerificationResult
    data object InvalidRecoveryKey : AuthVerificationResult
}

class GuardViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WaqasGuardApplication
    private val prefsRepo = app.preferencesRepository
    private val eventRepo = app.eventRepository

    val settings: StateFlow<GuardSettings> = prefsRepo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = GuardSettings()
    )

    val allEvents: StateFlow<List<SecurityEventEntity>> = eventRepo.allEvents.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val latestEvent: StateFlow<SecurityEventEntity?> = eventRepo.latestEvent.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null
    )

    // Live runtime states from foreground services & sensors
    val isMonitoringRunning: StateFlow<Boolean> = GuardRuntimeState.isMonitoringServiceRunning
    val screenOffActive: StateFlow<Boolean> = GuardRuntimeState.screenOffActive
    val screenOffCountdownSec: StateFlow<Int> = GuardRuntimeState.screenOffCountdownSec
    val trustedWindowRemainingSec: StateFlow<Int> = GuardRuntimeState.trustedScreenOffRemainingSec
    val tableMotionActive: StateFlow<Boolean> = GuardRuntimeState.tableMotionActive
    val tableMotionCountdownSec: StateFlow<Int> = GuardRuntimeState.tableMotionCountdownSec
    val isMotionCalibrated: StateFlow<Boolean> = GuardRuntimeState.isMotionCalibrated
    val liveMotionDelta: StateFlow<Float> = GuardRuntimeState.liveMotionDelta
    val smartwatchActive: StateFlow<Boolean> = GuardRuntimeState.smartwatchActive
    val bleConnectionState: StateFlow<BleConnectionState> = GuardRuntimeState.bleConnectionState
    val bleGraceRemainingSec: StateFlow<Int> = GuardRuntimeState.bleGraceRemainingSec
    val discoveredBleDevices: StateFlow<List<BleWatchDevice>> = GuardRuntimeState.discoveredBleDevices
    val faceVoiceActive: StateFlow<Boolean> = GuardRuntimeState.faceVoiceActive
    val alarmActive: StateFlow<Boolean> = GuardRuntimeState.alarmActive
    val alarmReason: StateFlow<String> = GuardRuntimeState.alarmTriggerReason
    val testAlarmPreviewActive: StateFlow<Boolean> = GuardRuntimeState.testAlarmPreviewActive

    private val _biometricStatus = MutableStateFlow(BiometricAuthHelper.inspectCapabilities(app))
    val biometricStatus: StateFlow<BiometricCapabilityStatus> = _biometricStatus.asStateFlow()

    private val _selectedHistoryFilter = MutableStateFlow(HistoryFilter.ALL)
    val selectedHistoryFilter: StateFlow<HistoryFilter> = _selectedHistoryFilter.asStateFlow()

    private val _lockoutRemainingSec = MutableStateFlow(0L)
    val lockoutRemainingSec: StateFlow<Long> = _lockoutRemainingSec.asStateFlow()

    init {
        viewModelScope.launch {
            while (isActive) {
                val until = settings.value.lockoutUntilMillis
                val remainingMs = (until - System.currentTimeMillis()).coerceAtLeast(0L)
                _lockoutRemainingSec.value = (remainingMs + 999L) / 1000L
                delay(500L)
            }
        }
    }

    fun refreshBiometricCapabilities() {
        _biometricStatus.value = BiometricAuthHelper.inspectCapabilities(app)
    }

    fun isBatteryOptimizationIgnored(): Boolean = runCatching {
        val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(app.packageName)
    }.getOrDefault(false)

    fun setHistoryFilter(filter: HistoryFilter) {
        _selectedHistoryFilter.value = filter
    }

    fun saveInitialSetup(
        ownerName: String,
        pin: String,
        recoveryCodeOut: (String) -> Unit
    ) {
        val pinHashed = PinSecurityManager.hashSecret(pin)
        val recoveryCode = PinSecurityManager.generateRecoveryCode()
        val normalizedRecovery = PinSecurityManager.normalizeRecoveryCode(recoveryCode)
        val recoveryHashed = PinSecurityManager.hashSecret(normalizedRecovery)

        viewModelScope.launch {
            prefsRepo.saveOwnerAndPin(
                ownerName = ownerName,
                pinHashBase64 = pinHashed.hashBase64,
                pinSaltBase64 = pinHashed.saltBase64,
                recoveryHashBase64 = recoveryHashed.hashBase64,
                recoverySaltBase64 = recoveryHashed.saltBase64
            )
            recoveryCodeOut(recoveryCode)
        }
    }

    fun finishOnboarding() {
        viewModelScope.launch {
            prefsRepo.completeOnboarding()
            eventRepo.logEvent(
                eventType = SecurityEventType.AUTH_SUCCESS,
                title = "Owner Security Setup Complete",
                details = "PBKDF2 PIN and recovery key configured by owner."
            )
        }
    }

    suspend fun verifyPin(pin: String): AuthVerificationResult {
        val current = prefsRepo.settingsFlow.first()
        val now = System.currentTimeMillis()
        if (current.lockoutUntilMillis > now) {
            val remSec = ((current.lockoutUntilMillis - now) + 999L) / 1000L
            return AuthVerificationResult.LockedOut(remSec)
        }

        val ok = PinSecurityManager.verifySecret(
            candidate = pin,
            expectedHashBase64 = current.pinHashBase64,
            saltBase64 = current.pinSaltBase64
        )
        return if (ok) {
            prefsRepo.resetAuthAttempts()
            eventRepo.logEvent(
                eventType = SecurityEventType.AUTH_SUCCESS,
                title = "Owner PIN Verified",
                details = "Owner authenticated via private PIN.",
                authMethod = "PIN",
                authSuccess = true
            )
            AuthVerificationResult.Success
        } else {
            val newAttempts = current.failedAuthAttempts + 1
            val lockoutDuration = PinSecurityManager.calculateLockoutDurationMs(newAttempts)
            val lockoutUntil = if (lockoutDuration > 0L) now + lockoutDuration else 0L
            prefsRepo.recordFailedAttempt(newAttempts, lockoutUntil)
            eventRepo.logEvent(
                eventType = SecurityEventType.AUTH_FAILED,
                title = "Failed PIN Attempt",
                details = "Attempt #$newAttempts failed.",
                authMethod = "PIN",
                authSuccess = false
            )
            if (lockoutDuration > 0L) {
                AuthVerificationResult.LockedOut(lockoutDuration / 1000L)
            } else {
                val remaining = (PinSecurityManager.MAX_FAILED_ATTEMPTS - newAttempts).coerceAtLeast(0)
                AuthVerificationResult.InvalidPin(remaining)
            }
        }
    }

    suspend fun verifyRecoveryCodeAndResetPin(
        recoveryInput: String,
        newPin: String
    ): AuthVerificationResult {
        val current = prefsRepo.settingsFlow.first()
        val normalized = PinSecurityManager.normalizeRecoveryCode(recoveryInput)
        val ok = PinSecurityManager.verifySecret(
            candidate = normalized,
            expectedHashBase64 = current.recoveryHashBase64,
            saltBase64 = current.recoverySaltBase64
        )
        return if (ok && PinSecurityManager.isValidPinFormat(newPin)) {
            val hashed = PinSecurityManager.hashSecret(newPin)
            prefsRepo.updatePinOnly(hashed.hashBase64, hashed.saltBase64)
            eventRepo.logEvent(
                eventType = SecurityEventType.AUTH_SUCCESS,
                title = "PIN Reset via Recovery Key",
                details = "Owner used offline recovery key to set a new PIN.",
                authMethod = "RECOVERY_CODE",
                authSuccess = true
            )
            AuthVerificationResult.Success
        } else {
            AuthVerificationResult.InvalidRecoveryKey
        }
    }

    fun recordBiometricAuthSuccess(label: String = "BIOMETRIC") {
        viewModelScope.launch {
            prefsRepo.resetAuthAttempts()
            eventRepo.logEvent(
                eventType = SecurityEventType.AUTH_SUCCESS,
                title = "Biometric Verification Succeeded",
                details = "Owner verified via Android BiometricPrompt ($label).",
                authMethod = label,
                authSuccess = true
            )
        }
    }

    fun armMode(mode: SecurityMode) {
        viewModelScope.launch {
            prefsRepo.setModeArmed(mode, true)
            SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_SYNC_MODES)
            eventRepo.logEvent(
                eventType = SecurityEventType.MODE_ARMED,
                title = "${modeLabel(mode)} Armed",
                details = "Monitoring service started for ${modeLabel(mode)}.",
                mode = mode
            )
        }
    }

    fun quickArmAllModes() {
        viewModelScope.launch {
            prefsRepo.setModeArmed(SecurityMode.SCREEN_OFF, true)
            prefsRepo.setModeArmed(SecurityMode.TABLE_MOTION, true)
            prefsRepo.setModeArmed(SecurityMode.FACE_VOICE, true)
            if (settings.value.smartwatchAddress.isNotBlank()) {
                prefsRepo.setModeArmed(SecurityMode.SMARTWATCH, true)
            }
            SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_SYNC_MODES)
            eventRepo.logEvent(
                eventType = SecurityEventType.MODE_ARMED,
                title = "Quick Arm All Activated",
                details = "All configured protection modes armed together."
            )
        }
    }

    fun disarmModeAuthenticated(mode: SecurityMode, authMethod: String) {
        viewModelScope.launch {
            prefsRepo.setModeArmed(mode, false)
            eventRepo.logEvent(
                eventType = SecurityEventType.MODE_DISARMED,
                title = "${modeLabel(mode)} Disarmed",
                details = "Disarmed after owner authentication ($authMethod).",
                mode = mode,
                authMethod = authMethod,
                authSuccess = true
            )
        }
    }

    fun disarmAllAuthenticated(authMethod: String) {
        viewModelScope.launch {
            prefsRepo.disarmAllModes()
            if (GuardRuntimeState.alarmActive.value) {
                val stopIntent = AlarmService.stopAuthenticatedIntent(app, authMethod)
                app.startService(stopIntent)
            }
            SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_STOP_MONITORING)
            eventRepo.logEvent(
                eventType = SecurityEventType.MODE_DISARMED,
                title = "All Protection Modes Disarmed",
                details = "Owner disarmed all protection via $authMethod.",
                authMethod = authMethod,
                authSuccess = true
            )
        }
    }

    fun stopAlarmAuthenticated(authMethod: String) {
        val stopIntent = AlarmService.stopAuthenticatedIntent(app, authMethod)
        app.startService(stopIntent)
    }

    fun activateTrustedScreenOffWindow() {
        SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_ACTIVATE_TRUSTED_WINDOW)
    }

    fun recalibrateMotionSensor() {
        SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_RECALIBRATE_MOTION)
    }

    fun triggerMotionTestAlert() {
        SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_TEST_MOTION_TRIGGER)
    }

    fun startBleScan() {
        SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_BLE_SCAN)
    }

    fun stopBleScan() {
        SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_BLE_STOP_SCAN)
    }

    fun selectAndConnectWatch(device: BleWatchDevice) {
        viewModelScope.launch {
            prefsRepo.updateSmartwatch(device.address, device.name)
            SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_BLE_CONNECT) {
                putExtra(SecurityMonitorService.EXTRA_BLE_ADDRESS, device.address)
                putExtra(SecurityMonitorService.EXTRA_BLE_NAME, device.name)
            }
        }
    }

    fun reconnectSavedWatch() {
        val s = settings.value
        if (s.smartwatchAddress.isNotBlank()) {
            SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_BLE_CONNECT) {
                putExtra(SecurityMonitorService.EXTRA_BLE_ADDRESS, s.smartwatchAddress)
                putExtra(SecurityMonitorService.EXTRA_BLE_NAME, s.smartwatchName)
            }
        }
    }

    fun triggerBleDisconnectTest() {
        SecurityMonitorService.startAction(app, SecurityMonitorService.ACTION_TEST_BLE_DISCONNECT)
    }

    fun toggleTestAlarm() {
        val intent = android.content.Intent(app, AlarmService::class.java).apply {
            action = if (GuardRuntimeState.testAlarmPreviewActive.value) {
                AlarmService.ACTION_STOP_TEST_ALARM
            } else {
                AlarmService.ACTION_TEST_ALARM
            }
        }
        androidx.core.content.ContextCompat.startForegroundService(app, intent)
    }

    fun updateScreenOffConfig(delaySec: Int, trustedWindowSec: Int) {
        viewModelScope.launch { prefsRepo.updateScreenOffConfig(delaySec, trustedWindowSec) }
    }

    fun updateTableMotionConfig(delaySec: Int, sensitivity: Float) {
        viewModelScope.launch { prefsRepo.updateTableMotionConfig(delaySec, sensitivity) }
    }

    fun updateSmartwatchGracePeriod(graceSec: Int) {
        viewModelScope.launch { prefsRepo.updateSmartwatchGracePeriod(graceSec) }
    }

    fun updateAlarmConfig(
        tone: AlarmTone,
        volumePercent: Int,
        vibrationEnabled: Boolean,
        flashlightEnabled: Boolean
    ) {
        viewModelScope.launch {
            prefsRepo.updateAlarmConfig(tone, volumePercent, vibrationEnabled, flashlightEnabled)
        }
    }

    fun updateAuthMethods(allowFingerprint: Boolean, allowFace: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateAuthMethods(
                allowPin = true,
                allowFingerprint = allowFingerprint,
                allowFace = allowFace
            )
        }
    }

    fun updateOwnerName(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { prefsRepo.updateOwnerName(name) }
    }

    fun changePin(newPin: String) {
        if (!PinSecurityManager.isValidPinFormat(newPin)) return
        val hashed = PinSecurityManager.hashSecret(newPin)
        viewModelScope.launch {
            prefsRepo.updatePinOnly(hashed.hashBase64, hashed.saltBase64)
            eventRepo.logEvent(
                eventType = SecurityEventType.AUTH_SUCCESS,
                title = "Owner PIN Changed",
                details = "Owner updated private security PIN."
            )
        }
    }

    fun regenerateRecoveryCode(onGenerated: (String) -> Unit) {
        val code = PinSecurityManager.generateRecoveryCode()
        val norm = PinSecurityManager.normalizeRecoveryCode(code)
        val hashed = PinSecurityManager.hashSecret(norm)
        viewModelScope.launch {
            val s = settings.value
            prefsRepo.saveOwnerAndPin(
                ownerName = s.ownerName,
                pinHashBase64 = s.pinHashBase64,
                pinSaltBase64 = s.pinSaltBase64,
                recoveryHashBase64 = hashed.hashBase64,
                recoverySaltBase64 = hashed.saltBase64
            )
            onGenerated(code)
        }
    }

    fun updateAutoStartOnBoot(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateAutoStartOnBoot(enabled) }
    }

    fun updateLanguage(languageCode: String) {
        viewModelScope.launch { prefsRepo.updateLanguage(languageCode) }
    }

    fun clearHistoryAuthenticated(authMethod: String) {
        viewModelScope.launch {
            eventRepo.clearAll()
            eventRepo.logEvent(
                eventType = SecurityEventType.AUTH_SUCCESS,
                title = "Security History Cleared",
                details = "History cleared after owner verification ($authMethod).",
                authMethod = authMethod,
                authSuccess = true
            )
        }
    }

    private fun modeLabel(mode: SecurityMode): String = when (mode) {
        SecurityMode.SCREEN_OFF -> "Screen-Off Protection"
        SecurityMode.TABLE_MOTION -> "Table & Movement"
        SecurityMode.SMARTWATCH -> "Smartwatch BLE"
        SecurityMode.FACE_VOICE -> "Biometric Guard"
    }
}
