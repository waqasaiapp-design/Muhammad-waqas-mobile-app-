package com.example.ui.settings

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.AlarmTone
import com.example.security.PinSecurityManager
import com.example.ui.GuardViewModel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary

@Composable
fun SettingsScreen(
    viewModel: GuardViewModel,
    onRequestAuthThen: (action: () -> Unit) -> Unit,
    onOpenTroubleshooting: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val testAlarmActive by viewModel.testAlarmPreviewActive.collectAsStateWithLifecycle()

    var showOwnerNameDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var newRecoveryCodeDialog by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall
                )
            }

            // Owner Profile & Credentials
            item {
                SettingsCard(title = "Owner Profile & Authentication") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Owner Name", style = MaterialTheme.typography.titleSmall)
                            Text(
                                settings.ownerName.ifBlank { "Owner" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { showOwnerNameDialog = true }) {
                            Text("Edit")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onRequestAuthThen { showChangePinDialog = true } },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_change_pin_button")
                        ) {
                            Text("Change PIN")
                        }
                        OutlinedButton(
                            onClick = {
                                onRequestAuthThen {
                                    viewModel.regenerateRecoveryCode { code ->
                                        newRecoveryCodeDialog = code
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_regen_recovery_button")
                        ) {
                            Text("New Recovery Key")
                        }
                    }

                    SettingsToggleRow(
                        title = "Allow Fingerprint Disarm",
                        checked = settings.allowFingerprintDisarm,
                        onCheckedChange = { checked ->
                            viewModel.updateAuthMethods(checked, settings.allowFaceDisarm)
                        }
                    )
                    SettingsToggleRow(
                        title = "Allow Face Biometric Disarm",
                        checked = settings.allowFaceDisarm,
                        onCheckedChange = { checked ->
                            viewModel.updateAuthMethods(settings.allowFingerprintDisarm, checked)
                        }
                    )
                }
            }

            // Alarm System Settings
            item {
                SettingsCard(title = "Alarm Siren & Alerts") {
                    Text(stringResource(R.string.alarm_tone_label), style = MaterialTheme.typography.titleSmall)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AlarmTone.entries.forEach { tone ->
                            FilterChip(
                                selected = settings.alarmTone == tone,
                                onClick = {
                                    viewModel.updateAlarmConfig(
                                        tone = tone,
                                        volumePercent = settings.alarmVolumePercent,
                                        vibrationEnabled = settings.vibrationEnabled,
                                        flashlightEnabled = settings.flashlightEnabled
                                    )
                                },
                                label = { Text(tone.displayName) }
                            )
                        }
                    }

                    Text(
                        text = "${stringResource(R.string.alarm_volume_label)}: ${settings.alarmVolumePercent}%",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = settings.alarmVolumePercent.toFloat(),
                        onValueChange = {
                            viewModel.updateAlarmConfig(
                                tone = settings.alarmTone,
                                volumePercent = it.toInt(),
                                vibrationEnabled = settings.vibrationEnabled,
                                flashlightEnabled = settings.flashlightEnabled
                            )
                        },
                        valueRange = 20f..100f
                    )

                    SettingsToggleRow(
                        title = stringResource(R.string.vibration_label),
                        checked = settings.vibrationEnabled,
                        onCheckedChange = {
                            viewModel.updateAlarmConfig(
                                tone = settings.alarmTone,
                                volumePercent = settings.alarmVolumePercent,
                                vibrationEnabled = it,
                                flashlightEnabled = settings.flashlightEnabled
                            )
                        }
                    )
                    SettingsToggleRow(
                        title = stringResource(R.string.flashlight_label),
                        checked = settings.flashlightEnabled,
                        onCheckedChange = {
                            viewModel.updateAlarmConfig(
                                tone = settings.alarmTone,
                                volumePercent = settings.alarmVolumePercent,
                                vibrationEnabled = settings.vibrationEnabled,
                                flashlightEnabled = it
                            )
                        }
                    )

                    OutlinedButton(
                        onClick = { viewModel.toggleTestAlarm() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (testAlarmActive) "Stop Test Alarm" else stringResource(R.string.test_alarm_btn))
                    }
                }
            }

            // Language & Startup Behavior
            item {
                SettingsCard(title = "Language & Device Behavior") {
                    Text(stringResource(R.string.language_label), style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = settings.languageCode == "en",
                            onClick = { viewModel.updateLanguage("en") },
                            label = { Text("English (LTR)") },
                            modifier = Modifier.testTag("settings_lang_en")
                        )
                        FilterChip(
                            selected = settings.languageCode == "ur",
                            onClick = { viewModel.updateLanguage("ur") },
                            label = { Text("اردو (RTL)") },
                            modifier = Modifier.testTag("settings_lang_ur")
                        )
                    }

                    SettingsToggleRow(
                        title = stringResource(R.string.boot_resume_label),
                        checked = settings.autoStartOnBoot,
                        onCheckedChange = { viewModel.updateAutoStartOnBoot(it) }
                    )

                    Button(
                        onClick = onOpenTroubleshooting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_troubleshooting_button")
                    ) {
                        Text(stringResource(R.string.troubleshooting_title))
                    }
                }
            }

            // Privacy & About
            item {
                SettingsCard(title = "Privacy, Security & About") {
                    Text(
                        text = "All PINs and recovery codes are salted and derived locally using PBKDF2WithHmacSHA256 (120,000 rounds) and encrypted with Android Keystore AES-256-GCM. No biometric templates, camera feeds, or cloud accounts are stored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${stringResource(R.string.brand_title)} • ${stringResource(R.string.brand_developer)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = NavyPrimary
                    )
                    Text(
                        text = stringResource(R.string.app_version_label),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }

    if (showOwnerNameDialog) {
        var nameInput by remember { mutableStateOf(settings.ownerName) }
        AlertDialog(
            onDismissRequest = { showOwnerNameDialog = false },
            title = { Text("Update Owner Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    label = { Text("Owner Name") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateOwnerName(nameInput)
                        showOwnerNameDialog = false
                    },
                    enabled = nameInput.trim().length >= 2
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showOwnerNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showChangePinDialog) {
        var pin1 by remember { mutableStateOf("") }
        var pin2 by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("Set New Private PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pin1,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin1 = it },
                        label = { Text("New PIN (4–8 digits)") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin2 = it },
                        label = { Text("Confirm New PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.changePin(pin1)
                        showChangePinDialog = false
                    },
                    enabled = PinSecurityManager.isValidPinFormat(pin1) && pin1 == pin2
                ) { Text("Update PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("Cancel") }
            }
        )
    }

    newRecoveryCodeDialog?.let { code ->
        AlertDialog(
            onDismissRequest = { newRecoveryCodeDialog = null },
            title = { Text(stringResource(R.string.recovery_code_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(code, fontFamily = JetBrainsMonoFamily, style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.recovery_code_desc), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = { newRecoveryCodeDialog = null }) { Text("Saved Safely") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = NavyPrimary)
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
