package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.preferences.GuardSettings
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricCapabilityStatus
import com.example.security.PinSecurityManager
import com.example.ui.AuthVerificationResult
import com.example.ui.theme.AlertRed
import com.example.ui.theme.GuardGreen
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyAccent
import kotlinx.coroutines.launch

@Composable
fun OwnerAuthDialog(
    title: String,
    subtitle: String,
    settings: GuardSettings,
    biometricStatus: BiometricCapabilityStatus,
    lockoutRemainingSec: Long,
    onVerifyPin: suspend (String) -> AuthVerificationResult,
    onVerifyRecovery: suspend (String, String) -> AuthVerificationResult,
    onBiometricSuccess: () -> Unit,
    onAuthenticated: (authMethod: String) -> Unit,
    onDismiss: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()

    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isRecoveryMode by remember { mutableStateOf(false) }
    var recoveryInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }

    val biometricAllowedByOwner = (settings.allowFingerprintDisarm || settings.allowFaceDisarm) &&
        biometricStatus.anyBiometricEnrolled &&
        activity != null

    Dialog(
        onDismissRequest = { onDismiss?.invoke() },
        properties = DialogProperties(
            dismissOnBackPress = onDismiss != null,
            dismissOnClickOutside = onDismiss != null,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecoveryMode) Icons.Filled.Key else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (lockoutRemainingSec > 0L && !isRecoveryMode) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.auth_locked_out, lockoutRemainingSec.toInt()),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = err,
                        color = AlertRed,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!isRecoveryMode) {
                    // PIN Dots Display
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val slots = maxOf(4, pinInput.length)
                        repeat(slots) { idx ->
                            val filled = idx < pinInput.length
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (filled) NavyPrimary
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Tactile Numeric Keypad
                    PinNumericKeypad(
                        enabled = lockoutRemainingSec <= 0L,
                        onDigit = { digit ->
                            if (pinInput.length < 8) {
                                pinInput += digit
                                errorMessage = null
                            }
                        },
                        onBackspace = {
                            if (pinInput.isNotEmpty()) {
                                pinInput = pinInput.dropLast(1)
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            scope.launch {
                                when (val res = onVerifyPin(pinInput)) {
                                    is AuthVerificationResult.Success -> {
                                        onAuthenticated("PIN")
                                    }
                                    is AuthVerificationResult.InvalidPin -> {
                                        pinInput = ""
                                        errorMessage = context.getString(
                                            R.string.auth_incorrect_pin,
                                            res.remainingAttempts
                                        )
                                    }
                                    is AuthVerificationResult.LockedOut -> {
                                        pinInput = ""
                                        errorMessage = context.getString(
                                            R.string.auth_locked_out,
                                            res.remainingSeconds.toInt()
                                        )
                                    }
                                    else -> Unit
                                }
                            }
                        },
                        enabled = pinInput.length >= 4 && lockoutRemainingSec <= 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_verify_pin_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = GuardGreen)
                    ) {
                        Text(stringResource(R.string.auth_verify_pin))
                    }

                    if (biometricAllowedByOwner && lockoutRemainingSec <= 0L) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = {
                                BiometricAuthHelper.authenticate(
                                    activity = activity!!,
                                    title = title,
                                    subtitle = subtitle,
                                    negativeButtonText = context.getString(R.string.auth_enter_pin),
                                    allowWeakBiometric = settings.allowFaceDisarm,
                                    onSuccess = {
                                        onBiometricSuccess()
                                        onAuthenticated("BIOMETRIC")
                                    },
                                    onFallbackToPin = { },
                                    onError = { msg -> errorMessage = msg }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("auth_biometric_button")
                        ) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.auth_use_biometric))
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = {
                            isRecoveryMode = true
                            errorMessage = null
                        }) {
                            Text(
                                text = stringResource(R.string.auth_use_recovery),
                                color = SkyAccent
                            )
                        }
                        if (onDismiss != null) {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.btn_back))
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = recoveryInput,
                        onValueChange = { recoveryInput = it.uppercase() },
                        label = { Text("Recovery Key (XXXX-XXXX-XXXX)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_recovery_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPinInput = it },
                        label = { Text("New Private PIN (4–8 digits)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_new_pin_input")
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val res = onVerifyRecovery(recoveryInput, newPinInput)
                                if (res is AuthVerificationResult.Success) {
                                    onAuthenticated("RECOVERY_CODE")
                                } else {
                                    errorMessage = "Invalid recovery key or PIN format."
                                }
                            }
                        },
                        enabled = recoveryInput.isNotBlank() && PinSecurityManager.isValidPinFormat(newPinInput),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Reset PIN & Authenticate")
                    }
                    TextButton(onClick = {
                        isRecoveryMode = false
                        errorMessage = null
                    }) {
                        Text(stringResource(R.string.btn_back))
                    }
                }
            }
        }
    }
}

@Composable
fun PinNumericKeypad(
    enabled: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "DEL")
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(modifier = Modifier.size(60.dp, 48.dp))
                        "DEL" -> IconButton(
                            onClick = onBackspace,
                            enabled = enabled,
                            modifier = Modifier
                                .size(60.dp, 48.dp)
                                .testTag("pin_key_backspace")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Backspace,
                                contentDescription = "Delete digit",
                                tint = NavyPrimary
                            )
                        }
                        else -> OutlinedButton(
                            onClick = { onDigit(key) },
                            enabled = enabled,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .size(60.dp, 48.dp)
                                .testTag("pin_key_$key")
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
