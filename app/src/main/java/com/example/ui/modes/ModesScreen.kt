package com.example.ui.modes

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.SecurityMode
import com.example.security.BiometricAuthHelper
import com.example.service.BleConnectionState
import com.example.service.MotionMonitorController
import com.example.ui.GuardViewModel
import com.example.ui.theme.GuardGreen
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModesScreen(
    viewModel: GuardViewModel,
    onRequestAuthForDisarmMode: (SecurityMode) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isMonitoringRunning.collectAsStateWithLifecycle()
    val screenOffActive by viewModel.screenOffActive.collectAsStateWithLifecycle()
    val screenOffCountdown by viewModel.screenOffCountdownSec.collectAsStateWithLifecycle()
    val trustedRemaining by viewModel.trustedWindowRemainingSec.collectAsStateWithLifecycle()
    val tableActive by viewModel.tableMotionActive.collectAsStateWithLifecycle()
    val tableCountdown by viewModel.tableMotionCountdownSec.collectAsStateWithLifecycle()
    val isCalibrated by viewModel.isMotionCalibrated.collectAsStateWithLifecycle()
    val liveDelta by viewModel.liveMotionDelta.collectAsStateWithLifecycle()
    val bleState by viewModel.bleConnectionState.collectAsStateWithLifecycle()
    val bleGrace by viewModel.bleGraceRemainingSec.collectAsStateWithLifecycle()
    val bleDevices by viewModel.discoveredBleDevices.collectAsStateWithLifecycle()
    val bioStatus by viewModel.biometricStatus.collectAsStateWithLifecycle()

    var bioCheckResult by remember { mutableStateOf<String?>(null) }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            viewModel.startBleScan()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Screen-Off & Unauthorized Lock Protection
            item {
                ModeSectionCard(
                    title = stringResource(R.string.mode_screen_off_title),
                    subtitle = stringResource(R.string.mode_screen_off_desc),
                    icon = Icons.Outlined.ScreenLockPortrait,
                    armed = settings.screenOffArmed,
                    statusLabel = when {
                        screenOffCountdown > 0 -> "Arming in ${screenOffCountdown}s"
                        screenOffActive && isServiceRunning -> "Active Foreground Monitor"
                        else -> "Disarmed"
                    },
                    onToggle = { arm ->
                        if (arm) viewModel.armMode(SecurityMode.SCREEN_OFF)
                        else onRequestAuthForDisarmMode(SecurityMode.SCREEN_OFF)
                    },
                    switchTag = "modes_screen_off_switch"
                ) {
                    Text(stringResource(R.string.arming_delay_label), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 3, 5, 10, 15).forEach { sec ->
                            FilterChip(
                                selected = settings.screenOffArmingDelaySec == sec,
                                onClick = {
                                    viewModel.updateScreenOffConfig(sec, settings.trustedScreenOffWindowSec)
                                },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    Text("Trusted Screen-Off Window", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = settings.trustedScreenOffWindowSec == sec,
                                onClick = {
                                    viewModel.updateScreenOffConfig(settings.screenOffArmingDelaySec, sec)
                                },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    if (settings.screenOffArmed) {
                        Button(
                            onClick = { viewModel.activateTrustedScreenOffWindow() },
                            colors = ButtonDefaults.buttonColors(containerColor = SkyAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("modes_trusted_window_button")
                        ) {
                            Icon(Icons.Filled.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (trustedRemaining > 0) {
                                    stringResource(R.string.trusted_window_active, trustedRemaining)
                                } else {
                                    stringResource(
                                        R.string.trusted_screen_off_btn,
                                        settings.trustedScreenOffWindowSec
                                    )
                                }
                            )
                        }
                    }

                    DisclosureBox(
                        title = stringResource(R.string.screen_off_limitation_title),
                        body = stringResource(R.string.screen_off_limitation_body)
                    )
                }
            }

            // 2. Table & Movement Anti-Theft Mode
            item {
                ModeSectionCard(
                    title = stringResource(R.string.mode_table_move_title),
                    subtitle = stringResource(R.string.mode_table_move_desc),
                    icon = Icons.Filled.Sensors,
                    armed = settings.tableMotionArmed,
                    statusLabel = when {
                        tableCountdown > 0 -> "Arming in ${tableCountdown}s"
                        tableActive && isServiceRunning -> if (isCalibrated) "Calibrated & Armed" else "Calibrating baseline…"
                        else -> "Disarmed"
                    },
                    onToggle = { arm ->
                        if (arm) viewModel.armMode(SecurityMode.TABLE_MOTION)
                        else onRequestAuthForDisarmMode(SecurityMode.TABLE_MOTION)
                    },
                    switchTag = "modes_table_motion_switch"
                ) {
                    Text(stringResource(R.string.arming_delay_label), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 5, 10, 15).forEach { sec ->
                            FilterChip(
                                selected = settings.tableArmingDelaySec == sec,
                                onClick = {
                                    viewModel.updateTableMotionConfig(sec, settings.motionSensitivity)
                                },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    val threshold = MotionMonitorController.thresholdForSensitivity(settings.motionSensitivity)
                    Text(
                        text = "${stringResource(R.string.sensitivity_label)}: ${(settings.motionSensitivity * 100).toInt()}% (Threshold: ${"%.2f".format(threshold)} m/s²)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = settings.motionSensitivity,
                        onValueChange = {
                            viewModel.updateTableMotionConfig(settings.tableArmingDelaySec, it)
                        },
                        valueRange = 0.1f..1.0f
                    )

                    if (tableActive && isServiceRunning) {
                        Text(
                            text = "Live Motion Delta: %.2f m/s²".format(liveDelta),
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = NavyPrimary
                        )
                        LinearProgressIndicator(
                            progress = { (liveDelta / 5f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (liveDelta >= threshold) MaterialTheme.colorScheme.error else GuardGreen
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.recalibrateMotionSensor() },
                            enabled = tableActive,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("modes_recalibrate_button")
                        ) {
                            Text(stringResource(R.string.calibrate_sensor))
                        }
                        OutlinedButton(
                            onClick = { viewModel.triggerMotionTestAlert() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("modes_test_motion_button")
                        ) {
                            Text(stringResource(R.string.test_motion_btn))
                        }
                    }
                }
            }

            // 3. Smartwatch BLE Connection Protection
            item {
                ModeSectionCard(
                    title = stringResource(R.string.mode_smartwatch_title),
                    subtitle = stringResource(R.string.mode_smartwatch_desc),
                    icon = Icons.Filled.Watch,
                    armed = settings.smartwatchArmed,
                    statusLabel = when (bleState) {
                        BleConnectionState.CONNECTED -> "Connected: ${settings.smartwatchName}"
                        BleConnectionState.GRACE_COUNTDOWN -> "Disconnected! Alarm in ${bleGrace}s"
                        BleConnectionState.SCANNING -> "Scanning BLE devices…"
                        BleConnectionState.CONNECTING -> "Connecting GATT…"
                        BleConnectionState.BLUETOOTH_OFF -> "Bluetooth is OFF"
                        BleConnectionState.PERMISSION_REQUIRED -> "Bluetooth permission required"
                        BleConnectionState.DISCONNECTED -> "Disconnected"
                    },
                    onToggle = { arm ->
                        if (arm) viewModel.armMode(SecurityMode.SMARTWATCH)
                        else onRequestAuthForDisarmMode(SecurityMode.SMARTWATCH)
                    },
                    switchTag = "modes_smartwatch_switch"
                ) {
                    if (settings.smartwatchName.isNotBlank()) {
                        Surface(
                            color = SkyContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("Paired Watch: ${settings.smartwatchName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    settings.smartwatchAddress,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    Text(stringResource(R.string.grace_period_label), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = settings.smartwatchGracePeriodSec == sec,
                                onClick = { viewModel.updateSmartwatchGracePeriod(sec) },
                                label = { Text("${sec}s") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_SCAN,
                                        Manifest.permission.BLUETOOTH_CONNECT
                                    )
                                } else {
                                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                                blePermissionLauncher.launch(perms)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("modes_ble_scan_button")
                        ) {
                            Icon(Icons.Filled.BluetoothSearching, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (bleState == BleConnectionState.SCANNING) {
                                    stringResource(R.string.stop_scan_btn)
                                } else {
                                    stringResource(R.string.scan_ble_btn)
                                }
                            )
                        }
                        if (settings.smartwatchAddress.isNotBlank()) {
                            OutlinedButton(
                                onClick = { viewModel.reconnectSavedWatch() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(stringResource(R.string.reconnect_ble_btn))
                            }
                        }
                    }

                    if (bleDevices.isNotEmpty()) {
                        Text("Nearby BLE Devices", style = MaterialTheme.typography.titleSmall)
                        bleDevices.take(5).forEach { dev ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectAndConnectWatch(dev) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                        Text(dev.address, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text("${dev.rssi} dBm", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { viewModel.triggerBleDisconnectTest() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("modes_test_ble_button")
                    ) {
                        Text(stringResource(R.string.test_ble_disconnect_btn))
                    }

                    DisclosureBox(
                        title = "BLE Watch Compatibility",
                        body = stringResource(R.string.ble_limitation_body)
                    )
                }
            }

            // 4. Face & Voice Owner Protection Mode
            item {
                ModeSectionCard(
                    title = stringResource(R.string.mode_face_voice_title),
                    subtitle = stringResource(R.string.mode_face_voice_desc),
                    icon = Icons.Filled.Face,
                    armed = settings.faceVoiceArmed,
                    statusLabel = if (settings.faceVoiceArmed && isServiceRunning) {
                        "Active • BiometricPrompt Enforced"
                    } else {
                        "Disarmed"
                    },
                    onToggle = { arm ->
                        if (arm) viewModel.armMode(SecurityMode.FACE_VOICE)
                        else onRequestAuthForDisarmMode(SecurityMode.FACE_VOICE)
                    },
                    switchTag = "modes_face_voice_switch"
                ) {
                    Text(
                        text = bioStatus.hardwareStatusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NavyPrimary
                    )
                    if (bioStatus.anyBiometricEnrolled && activity != null) {
                        Button(
                            onClick = {
                                BiometricAuthHelper.authenticate(
                                    activity = activity,
                                    title = "Verify Owner Identity",
                                    subtitle = "Uses Android BiometricPrompt (Face / Fingerprint)",
                                    negativeButtonText = "Cancel",
                                    allowWeakBiometric = settings.allowFaceDisarm,
                                    onSuccess = {
                                        bioCheckResult = "Owner biometric verification succeeded."
                                        viewModel.recordBiometricAuthSuccess("MODE_VERIFY")
                                    },
                                    onFallbackToPin = { bioCheckResult = "Canceled by owner." },
                                    onError = { err -> bioCheckResult = err }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("modes_verify_biometric_button")
                        ) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Verify with BiometricPrompt")
                        }
                    }
                    bioCheckResult?.let {
                        Text(it, style = MaterialTheme.typography.labelLarge, color = GuardGreen)
                    }

                    DisclosureBox(
                        title = "Face & Voice Security Transparency",
                        body = stringResource(R.string.face_voice_disclosure)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    armed: Boolean,
    statusLabel: String,
    onToggle: (Boolean) -> Unit,
    switchTag: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = if (armed) GuardGreen else NavyPrimary)
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (armed) GuardGreen else SkyAccent
                        )
                    }
                }
                Switch(
                    checked = armed,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag(switchTag)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

@Composable
private fun DisclosureBox(title: String, body: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = NavyPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, color = NavyPrimary)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
