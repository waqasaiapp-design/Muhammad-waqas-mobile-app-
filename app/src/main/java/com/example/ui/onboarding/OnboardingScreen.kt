package com.example.ui.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.security.BiometricAuthHelper
import com.example.security.PinSecurityManager
import com.example.service.BleConnectionState
import com.example.ui.GuardViewModel
import com.example.ui.theme.GuardGreen
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SoftCanvas
import kotlin.math.sqrt

@Composable
fun OnboardingScreen(
    viewModel: GuardViewModel,
    onOnboardingFinished: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bioStatus by viewModel.biometricStatus.collectAsStateWithLifecycle()
    val testAlarmActive by viewModel.testAlarmPreviewActive.collectAsStateWithLifecycle()
    val bleState by viewModel.bleConnectionState.collectAsStateWithLifecycle()
    val bleDevices by viewModel.discoveredBleDevices.collectAsStateWithLifecycle()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var ownerName by rememberSaveable { mutableStateOf("") }
    var pin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var generatedRecoveryCode by rememberSaveable { mutableStateOf("") }
    var biometricVerified by rememberSaveable { mutableStateOf(false) }
    var biometricMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var permissionsStatusMsg by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = step > 0) {
        step--
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionsStatusMsg = if (granted) {
            "Notification permission granted."
        } else {
            "Notification permission denied. Alarms may not display visibly."
        }
    }

    val bleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        permissionsStatusMsg = if (allGranted) {
            "Bluetooth permissions granted."
        } else {
            "Bluetooth permissions denied. Smartwatch mode will require permission later."
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Top Progress Bar & Step Counter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = NavyPrimary
                )
                Text(
                    text = "${step + 1} / 9",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (step + 1) / 9f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = GuardGreen,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (step) {
                    // 1. Welcome Screen
                    0 -> {
                        Image(
                            painter = painterResource(id = R.drawable.img_onboarding_shield_1797017795560),
                            contentDescription = "Waqas Phone Guard protection illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(22.dp))
                        )
                        Text(
                            text = stringResource(R.string.onboarding_welcome_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = NavyPrimary
                        )
                        Text(
                            text = stringResource(R.string.onboarding_welcome_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = stringResource(R.string.language_label),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilterChip(
                                        selected = settings.languageCode == "en",
                                        onClick = { viewModel.updateLanguage("en") },
                                        label = { Text("English (LTR)") },
                                        modifier = Modifier.testTag("onboarding_lang_en")
                                    )
                                    FilterChip(
                                        selected = settings.languageCode == "ur",
                                        onClick = { viewModel.updateLanguage("ur") },
                                        label = { Text("اردو (RTL)") },
                                        modifier = Modifier.testTag("onboarding_lang_ur")
                                    )
                                }
                            }
                        }

                        Text(
                            text = "${stringResource(R.string.brand_developer)} • ${stringResource(R.string.brand_tagline)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkyAccent
                        )
                    }

                    // 2. Owner Name Setup
                    1 -> {
                        StepHeader(
                            icon = Icons.Filled.Person,
                            title = stringResource(R.string.onboarding_owner_title),
                            subtitle = "Personalize your device protection profile. No public accounts or default passwords are created."
                        )
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text(stringResource(R.string.onboarding_owner_hint)) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_owner_name_input")
                        )
                    }

                    // 3. Create Private PIN + Recovery Key
                    2 -> {
                        StepHeader(
                            icon = Icons.Filled.Key,
                            title = stringResource(R.string.onboarding_pin_title),
                            subtitle = stringResource(R.string.onboarding_pin_subtitle)
                        )
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                            label = { Text("Private PIN (4–8 digits)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_pin_input")
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                            label = { Text("Confirm Private PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            isError = confirmPin.isNotEmpty() && confirmPin != pin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_confirm_pin_input")
                        )
                        if (generatedRecoveryCode.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = stringResource(R.string.recovery_code_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = generatedRecoveryCode,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = NavyPrimary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.recovery_code_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }

                    // 4. Biometric Setup
                    3 -> {
                        StepHeader(
                            icon = Icons.Filled.Fingerprint,
                            title = stringResource(R.string.onboarding_biometric_title),
                            subtitle = bioStatus.hardwareStatusMessage
                        )
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Fingerprint Hardware: ${if (bioStatus.hasFingerprintHardware) "Detected" else "Not detected"}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Face Hardware: ${if (bioStatus.hasFaceHardware) "Detected" else "Not detected"}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Waqas Phone Guard uses Android BiometricPrompt directly. Biometric templates are never accessed or stored by the app.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (bioStatus.anyBiometricEnrolled && activity != null) {
                                    Button(
                                        onClick = {
                                            BiometricAuthHelper.authenticate(
                                                activity = activity,
                                                title = "Verify Owner Biometrics",
                                                subtitle = "Confirm fingerprint or face authentication works",
                                                negativeButtonText = "Skip",
                                                allowWeakBiometric = true,
                                                onSuccess = {
                                                    biometricVerified = true
                                                    biometricMessage = "Biometric verification succeeded!"
                                                    viewModel.recordBiometricAuthSuccess("ONBOARDING_BIOMETRIC")
                                                },
                                                onFallbackToPin = {
                                                    biometricMessage = "PIN fallback works."
                                                },
                                                onError = { err ->
                                                    biometricMessage = err
                                                }
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("onboarding_test_biometric_button")
                                    ) {
                                        Text(if (biometricVerified) "Biometric Verified" else "Test BiometricPrompt")
                                    }
                                }
                                biometricMessage?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (biometricVerified) GuardGreen else SkyAccent
                                    )
                                }
                            }
                        }
                    }

                    // 5. Required Permissions with Explanations
                    4 -> {
                        StepHeader(
                            icon = Icons.Filled.NotificationsActive,
                            title = stringResource(R.string.onboarding_permissions_title),
                            subtitle = "Grant only the permissions needed for your active security features."
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            PermissionExplainCard(
                                title = "Security Notifications (Required for Android 13+)",
                                description = "Displays persistent protection status and high-priority alarm alerts when triggered.",
                                buttonLabel = "Grant Notifications",
                                testTag = "onboarding_grant_notif_button",
                                onClick = {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            )
                        }
                        PermissionExplainCard(
                            title = "Bluetooth LE Smartwatch Monitoring (Optional)",
                            description = "Required only if you enable Smartwatch BLE Protection to scan and detect watch disconnect.",
                            buttonLabel = "Grant Bluetooth LE",
                            testTag = "onboarding_grant_ble_button",
                            onClick = {
                                val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_SCAN,
                                        Manifest.permission.BLUETOOTH_CONNECT
                                    )
                                } else {
                                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                                bleLauncher.launch(perms)
                            }
                        )
                        PermissionExplainCard(
                            title = "Battery Optimization Exemption (Recommended)",
                            description = "Helps prevent Android OEMs from killing the Foreground Service while Screen-Off or Table monitoring is armed.",
                            buttonLabel = if (viewModel.isBatteryOptimizationIgnored()) "Already Exempt" else "Open Battery Settings",
                            testTag = "onboarding_battery_opt_button",
                            onClick = {
                                runCatching {
                                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    context.startActivity(intent)
                                }
                            }
                        )
                        permissionsStatusMsg?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NavyPrimary
                            )
                        }
                    }

                    // 6. Test Alarm
                    5 -> {
                        StepHeader(
                            icon = Icons.Filled.VolumeUp,
                            title = "Test Loud Siren Alarm",
                            subtitle = "Play a 5-second preview of the alarm siren, vibration, and rear flashlight strobe."
                        )
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Tone: ${settings.alarmTone.displayName} • Volume: ${settings.alarmVolumePercent}%",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Button(
                                    onClick = { viewModel.toggleTestAlarm() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (testAlarmActive) MaterialTheme.colorScheme.error else NavyPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("onboarding_test_alarm_button")
                                ) {
                                    Text(if (testAlarmActive) "Stop Test Alarm" else stringResource(R.string.test_alarm_btn))
                                }
                            }
                        }
                    }

                    // 7. Test Motion Sensor (Live Real Accelerometer)
                    6 -> {
                        StepHeader(
                            icon = Icons.Filled.Sensors,
                            title = "Test Accelerometer Motion Sensor",
                            subtitle = "Tilt or gently lift your phone to verify real SensorManager telemetry."
                        )
                        LiveAccelerometerTestCard()
                    }

                    // 8. Optional Smartwatch Pairing
                    7 -> {
                        StepHeader(
                            icon = Icons.Filled.Watch,
                            title = stringResource(R.string.onboarding_watch_title),
                            subtitle = stringResource(R.string.ble_limitation_body)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (bleState == BleConnectionState.SCANNING) viewModel.stopBleScan()
                                    else viewModel.startBleScan()
                                },
                                modifier = Modifier.testTag("onboarding_ble_scan_button")
                            ) {
                                Icon(Icons.Filled.BluetoothSearching, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (bleState == BleConnectionState.SCANNING) {
                                        stringResource(R.string.stop_scan_btn)
                                    } else {
                                        stringResource(R.string.scan_ble_btn)
                                    }
                                )
                            }
                        }
                        if (settings.smartwatchAddress.isNotBlank()) {
                            Text(
                                text = "Selected: ${settings.smartwatchName} (${settings.smartwatchAddress})",
                                style = MaterialTheme.typography.labelLarge,
                                color = GuardGreen
                            )
                        }
                        bleDevices.take(6).forEach { dev ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.selectAndConnectWatch(dev) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            dev.address,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text("${dev.rssi} dBm", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    // 9. Security Setup Complete
                    8 -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(88.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = GuardGreen,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.onboarding_complete_title),
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Owner: ${ownerName.ifBlank { settings.ownerName }} • Private PIN protected with PBKDF2-HMAC-SHA256 & Android Keystore.",
                                style = MaterialTheme.typography.bodyLarge,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Navigation Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("onboarding_back_button")
                    ) {
                        Text(stringResource(R.string.btn_back))
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (step in listOf(3, 4, 5, 6, 7)) {
                        TextButton(
                            onClick = { step++ },
                            modifier = Modifier.testTag("onboarding_skip_button")
                        ) {
                            Text(stringResource(R.string.btn_skip))
                        }
                    }

                    val canContinue = when (step) {
                        1 -> ownerName.trim().length >= 2
                        2 -> PinSecurityManager.isValidPinFormat(pin) && pin == confirmPin
                        else -> true
                    }

                    Button(
                        onClick = {
                            when (step) {
                                2 -> {
                                    if (generatedRecoveryCode.isBlank()) {
                                        viewModel.saveInitialSetup(ownerName, pin) { code ->
                                            generatedRecoveryCode = code
                                        }
                                    } else {
                                        step++
                                    }
                                }
                                8 -> {
                                    viewModel.finishOnboarding()
                                    onOnboardingFinished()
                                }
                                else -> step++
                            }
                        },
                        enabled = canContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (step == 8) GuardGreen else NavyPrimary
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("onboarding_continue_button")
                    ) {
                        Text(
                            when (step) {
                                2 -> if (generatedRecoveryCode.isBlank()) "Generate PIN & Recovery Key" else stringResource(R.string.btn_continue)
                                8 -> stringResource(R.string.btn_finish_setup)
                                else -> stringResource(R.string.btn_continue)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = NavyPrimary)
        }
        Column {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
        }
    }
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun PermissionExplainCard(
    title: String,
    description: String,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.testTag(testTag)
            ) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
private fun LiveAccelerometerTestCard() {
    val context = LocalContext.current
    var liveDelta by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accel == null) {
            hasSensor = false
            onDispose { }
        } else {
            var baseX = 0f
            var baseY = 0f
            var baseZ = SensorManager.GRAVITY_EARTH
            var initialized = false
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    if (!initialized) {
                        baseX = x
                        baseY = y
                        baseZ = z
                        initialized = true
                    } else {
                        val dx = x - baseX
                        val dy = y - baseY
                        val dz = z - baseZ
                        liveDelta = sqrt(dx * dx + dy * dy + dz * dz)
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            onDispose { sm.unregisterListener(listener) }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!hasSensor) {
                Text(
                    text = "No hardware accelerometer detected on this device.",
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Text(
                    text = "Live Motion Delta: %.2f m/s²".format(liveDelta),
                    fontFamily = JetBrainsMonoFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (liveDelta > 1.2f) GuardGreen else NavyPrimary
                )
                LinearProgressIndicator(
                    progress = { (liveDelta / 5f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp)),
                    color = if (liveDelta > 1.2f) GuardGreen else SkyAccent
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (liveDelta > 1.2f) Icons.Filled.CheckCircle else Icons.Filled.Security,
                        contentDescription = null,
                        tint = if (liveDelta > 1.2f) GuardGreen else SkyAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (liveDelta > 1.2f) "Motion detected successfully!" else "Gently move or tilt device to test",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}
