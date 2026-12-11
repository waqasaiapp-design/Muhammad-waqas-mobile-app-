package com.example.ui.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.SecurityMode
import com.example.service.BleConnectionState
import com.example.ui.GuardViewModel
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.GuardGreen
import com.example.ui.theme.GuardGreenContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavySecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyContainer
import java.text.DateFormat
import java.util.Date

@Composable
fun DashboardScreen(
    viewModel: GuardViewModel,
    onRequestAuthForDisarmAll: () -> Unit,
    onRequestAuthForDisarmMode: (SecurityMode) -> Unit,
    onRequestAuthForStopAlarm: () -> Unit,
    onOpenModes: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isServiceRunning by viewModel.isMonitoringRunning.collectAsStateWithLifecycle()
    val screenOffActive by viewModel.screenOffActive.collectAsStateWithLifecycle()
    val screenOffCountdown by viewModel.screenOffCountdownSec.collectAsStateWithLifecycle()
    val trustedWindowSec by viewModel.trustedWindowRemainingSec.collectAsStateWithLifecycle()
    val tableActive by viewModel.tableMotionActive.collectAsStateWithLifecycle()
    val tableCountdown by viewModel.tableMotionCountdownSec.collectAsStateWithLifecycle()
    val calibrated by viewModel.isMotionCalibrated.collectAsStateWithLifecycle()
    val bleState by viewModel.bleConnectionState.collectAsStateWithLifecycle()
    val bleGrace by viewModel.bleGraceRemainingSec.collectAsStateWithLifecycle()
    val faceVoiceActive by viewModel.faceVoiceActive.collectAsStateWithLifecycle()
    val alarmActive by viewModel.alarmActive.collectAsStateWithLifecycle()
    val alarmReason by viewModel.alarmReason.collectAsStateWithLifecycle()
    val testAlarmActive by viewModel.testAlarmPreviewActive.collectAsStateWithLifecycle()
    val latestEvent by viewModel.latestEvent.collectAsStateWithLifecycle()

    val anyArmingCountdown = (screenOffCountdown > 0) || (tableCountdown > 0)
    val realActiveCount = listOf(
        screenOffActive && isServiceRunning,
        tableActive && isServiceRunning,
        settings.smartwatchArmed && isServiceRunning,
        faceVoiceActive && isServiceRunning
    ).count { it }

    val statusCardColor by animateColorAsState(
        targetValue = when {
            alarmActive -> AlertRed
            realActiveCount > 0 -> NavyPrimary
            anyArmingCountdown -> SkyAccent
            else -> NavySecondary
        },
        label = "status_bg"
    )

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
            // Brand Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_launcher_badge_1797017793711),
                            contentDescription = "Waqas Phone Guard logo",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.brand_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = NavyPrimary
                            )
                            Text(
                                text = "${stringResource(R.string.brand_developer)} • ${stringResource(R.string.brand_tagline)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = if (isServiceRunning) GuardGreenContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Text(
                            text = if (isServiceRunning) "FGS LIVE" else "IDLE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isServiceRunning) GuardGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Active Alarm Alert Banner
            item {
                AnimatedVisibility(visible = alarmActive) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlertRedContainer),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = AlertRed
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.status_alarm_active),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlertRed,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = alarmReason.ifBlank { "Unauthorized trigger detected" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = NavyPrimary
                            )
                            Button(
                                onClick = onRequestAuthForStopAlarm,
                                colors = ButtonDefaults.buttonColors(containerColor = AlertRed),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("dashboard_stop_alarm_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.stop_alarm_auth))
                            }
                        }
                    }
                }
            }

            // Hero Overall Protection Status Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = statusCardColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_guard_hero_1797017794534),
                                contentDescription = "Device protection status artwork",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                statusCardColor.copy(alpha = 0.92f)
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (realActiveCount > 0) GuardGreen else PureWhite.copy(alpha = 0.2f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = PureWhite,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = when {
                                            alarmActive -> stringResource(R.string.status_alarm_active)
                                            screenOffCountdown > 0 -> stringResource(R.string.status_arming, screenOffCountdown)
                                            tableCountdown > 0 -> stringResource(R.string.status_arming, tableCountdown)
                                            realActiveCount > 0 -> stringResource(R.string.status_armed)
                                            else -> stringResource(R.string.status_disarmed)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${stringResource(R.string.owner_greeting, settings.ownerName.ifBlank { "Owner" })} • ${stringResource(R.string.status_active_modes_count, realActiveCount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PureWhite.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.quickArmAllModes() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GuardGreen,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("quick_arm_all_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.quick_arm_all),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (settings.anyModeArmed || isServiceRunning) {
                                OutlinedButton(
                                    onClick = onRequestAuthForDisarmAll,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("disarm_all_button")
                                ) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.disarm_all),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Trusted Screen-Off Quick Action when Screen-Off Protection is Armed
            if (settings.screenOffArmed && isServiceRunning) {
                item {
                    Surface(
                        color = SkyContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (trustedWindowSec > 0) {
                                        stringResource(R.string.trusted_window_active, trustedWindowSec)
                                    } else {
                                        "Need to lock your phone intentionally?"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NavyPrimary
                                )
                                Text(
                                    text = "Temporarily pause Screen-Off trigger without disarming.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            FilledTonalButton(
                                onClick = { viewModel.activateTrustedScreenOffWindow() },
                                modifier = Modifier.testTag("dashboard_trusted_lock_button")
                            ) {
                                Text("${settings.trustedScreenOffWindowSec}s")
                            }
                        }
                    }
                }
            }

            // Four Independent Protection Mode Cards (Responsive 1 or 2 columns)
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val twoColumns = maxWidth >= 560.dp
                    val modeItems = listOf(
                        ModeCardData(
                            mode = SecurityMode.SCREEN_OFF,
                            title = stringResource(R.string.mode_screen_off_title),
                            icon = Icons.Outlined.ScreenLockPortrait,
                            isToggledOn = settings.screenOffArmed,
                            liveStatus = when {
                                screenOffCountdown > 0 -> "Arming in ${screenOffCountdown}s"
                                screenOffActive && isServiceRunning -> "Active • Monitoring Lock"
                                settings.screenOffArmed && !isServiceRunning -> "Service Inactive"
                                else -> "Disarmed"
                            },
                            isLiveActive = screenOffActive && isServiceRunning,
                            testTag = "mode_card_screen_off"
                        ),
                        ModeCardData(
                            mode = SecurityMode.TABLE_MOTION,
                            title = stringResource(R.string.mode_table_move_title),
                            icon = Icons.Filled.Sensors,
                            isToggledOn = settings.tableMotionArmed,
                            liveStatus = when {
                                tableCountdown > 0 -> "Arming in ${tableCountdown}s"
                                tableActive && isServiceRunning -> if (calibrated) "Active • Calibrated" else "Calibrating…"
                                settings.tableMotionArmed && !isServiceRunning -> "Service Inactive"
                                else -> "Disarmed"
                            },
                            isLiveActive = tableActive && isServiceRunning,
                            testTag = "mode_card_table_motion"
                        ),
                        ModeCardData(
                            mode = SecurityMode.SMARTWATCH,
                            title = stringResource(R.string.mode_smartwatch_title),
                            icon = Icons.Filled.Watch,
                            isToggledOn = settings.smartwatchArmed,
                            liveStatus = when {
                                !settings.smartwatchArmed -> if (settings.smartwatchName.isNotBlank()) "Paired: ${settings.smartwatchName}" else "No watch paired"
                                bleState == BleConnectionState.CONNECTED -> "Connected • ${settings.smartwatchName}"
                                bleState == BleConnectionState.GRACE_COUNTDOWN -> "Grace countdown ${bleGrace}s"
                                else -> "Watch ${bleState.name.lowercase()}"
                            },
                            isLiveActive = settings.smartwatchArmed && isServiceRunning && bleState == BleConnectionState.CONNECTED,
                            testTag = "mode_card_smartwatch"
                        ),
                        ModeCardData(
                            mode = SecurityMode.FACE_VOICE,
                            title = stringResource(R.string.mode_face_voice_title),
                            icon = Icons.Filled.Face,
                            isToggledOn = settings.faceVoiceArmed,
                            liveStatus = if (faceVoiceActive && isServiceRunning) {
                                "Active • BiometricPrompt Guard"
                            } else {
                                "Disarmed"
                            },
                            isLiveActive = faceVoiceActive && isServiceRunning,
                            testTag = "mode_card_face_voice"
                        )
                    )

                    if (twoColumns) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            modeItems.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowItems.forEach { card ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            DashboardModeCard(
                                                data = card,
                                                onToggle = { arm ->
                                                    if (arm) viewModel.armMode(card.mode)
                                                    else onRequestAuthForDisarmMode(card.mode)
                                                },
                                                onCardClick = onOpenModes
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            modeItems.forEach { card ->
                                DashboardModeCard(
                                    data = card,
                                    onToggle = { arm ->
                                        if (arm) viewModel.armMode(card.mode)
                                        else onRequestAuthForDisarmMode(card.mode)
                                    },
                                    onCardClick = onOpenModes
                                )
                            }
                        }
                    }
                }
            }

            // Last Security Event + Test Siren Row
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenHistory() }
                        .testTag("dashboard_last_event_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = NavyPrimary)
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.last_security_event),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkyAccent
                                )
                                Text(
                                    text = latestEvent?.title ?: stringResource(R.string.no_events_yet),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                latestEvent?.let { ev ->
                                    Text(
                                        text = DateFormat.getDateTimeInstance(
                                            DateFormat.SHORT,
                                            DateFormat.SHORT
                                        ).format(Date(ev.timestamp)),
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = "Open history",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Siren Test Card
            item {
                OutlinedButton(
                    onClick = { viewModel.toggleTestAlarm() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("dashboard_test_alarm_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.VolumeUp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (testAlarmActive) "Stop Test Alarm Preview"
                        else stringResource(R.string.test_alarm_btn)
                    )
                }
            }
        }
    }
}

private data class ModeCardData(
    val mode: SecurityMode,
    val title: String,
    val icon: ImageVector,
    val isToggledOn: Boolean,
    val liveStatus: String,
    val isLiveActive: Boolean,
    val testTag: String
)

@Composable
private fun DashboardModeCard(
    data: ModeCardData,
    onToggle: (Boolean) -> Unit,
    onCardClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() }
            .testTag(data.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (data.isLiveActive) GuardGreenContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = data.icon,
                        contentDescription = null,
                        tint = if (data.isLiveActive) GuardGreen else NavyPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = data.liveStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (data.isLiveActive) GuardGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = data.isToggledOn,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = GuardGreen,
                    checkedThumbColor = PureWhite
                ),
                modifier = Modifier.testTag("${data.testTag}_switch")
            )
        }
    }
}
