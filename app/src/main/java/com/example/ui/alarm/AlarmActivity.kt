package com.example.ui.alarm

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.GuardViewModel
import com.example.ui.components.OwnerAuthDialog
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WaqasPhoneGuardTheme

/**
 * Full-screen anti-theft siren alert screen launched over the lock screen.
 * Intentionally blocks back navigation and requires Owner PIN or BiometricPrompt to disarm.
 */
class AlarmActivity : FragmentActivity() {

    private val viewModel: GuardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            WaqasPhoneGuardTheme {
                val alarmActive by viewModel.alarmActive.collectAsStateWithLifecycle()
                val reason by viewModel.alarmReason.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val bioStatus by viewModel.biometricStatus.collectAsStateWithLifecycle()
                val lockoutSec by viewModel.lockoutRemainingSec.collectAsStateWithLifecycle()

                var showAuthDialog by remember { mutableStateOf(false) }

                // Prevent bypassing the alarm using hardware/gesture back button
                BackHandler(enabled = alarmActive) {
                    showAuthDialog = true
                }

                LaunchedEffect(alarmActive) {
                    if (!alarmActive) {
                        finish()
                    }
                }

                val pulse = rememberInfiniteTransition(label = "alarm_pulse")
                val scale by pulse.animateFloat(
                    initialValue = 0.94f,
                    targetValue = 1.12f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(550),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "pulse_scale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(AlertRedDeep, AlertRed, Color(0xFFB91C1C))
                            )
                        )
                        .safeDrawingPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = PureWhite.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.brand_title),
                                color = PureWhite,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        Box(
                            modifier = Modifier
                                .size(136.dp)
                                .scale(scale)
                                .background(PureWhite.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = "Active security siren",
                                tint = PureWhite,
                                modifier = Modifier.size(68.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(28.dp))

                        Text(
                            text = stringResource(R.string.notif_alarm_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Surface(
                            color = PureWhite.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reason.ifBlank { "Unauthorized device event detected" },
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(36.dp))

                        Button(
                            onClick = { showAuthDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PureWhite,
                                contentColor = NavyPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .testTag("alarm_authenticate_stop_button")
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null)
                            Spacer(modifier = Modifier.size(10.dp))
                            Text(
                                text = stringResource(R.string.stop_alarm_auth),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (showAuthDialog) {
                    OwnerAuthDialog(
                        title = stringResource(R.string.auth_required_title),
                        subtitle = "Verify owner identity to silence the alarm",
                        settings = settings,
                        biometricStatus = bioStatus,
                        lockoutRemainingSec = lockoutSec,
                        onVerifyPin = { pin -> viewModel.verifyPin(pin) },
                        onVerifyRecovery = { rec, newPin ->
                            viewModel.verifyRecoveryCodeAndResetPin(rec, newPin)
                        },
                        onBiometricSuccess = { viewModel.recordBiometricAuthSuccess() },
                        onAuthenticated = { method ->
                            viewModel.stopAlarmAuthenticated(method)
                            showAuthDialog = false
                            finish()
                        },
                        onDismiss = { showAuthDialog = false }
                    )
                }
            }
        }
    }
}
