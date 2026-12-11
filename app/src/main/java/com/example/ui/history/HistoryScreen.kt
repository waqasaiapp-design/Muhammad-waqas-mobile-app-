package com.example.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.SecurityEventEntity
import com.example.data.local.SecurityEventType
import com.example.ui.GuardViewModel
import com.example.ui.HistoryFilter
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.GuardGreen
import com.example.ui.theme.GuardGreenContainer
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SkyContainer
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    viewModel: GuardViewModel,
    onRequestAuthClearHistory: () -> Unit
) {
    val events by viewModel.allEvents.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedHistoryFilter.collectAsStateWithLifecycle()

    val filteredEvents = events.filter { event ->
        when (selectedFilter) {
            HistoryFilter.ALL -> true
            HistoryFilter.SCREEN_LOCK -> event.eventType == SecurityEventType.SCREEN_OFF ||
                event.eventType == SecurityEventType.LOCK_STATE
            HistoryFilter.MOVEMENT -> event.eventType == SecurityEventType.MOVEMENT_ALERT
            HistoryFilter.SMARTWATCH -> event.eventType == SecurityEventType.SMARTWATCH_DISCONNECT
            HistoryFilter.ALARMS -> event.eventType == SecurityEventType.ALARM_STARTED ||
                event.eventType == SecurityEventType.ALARM_STOPPED
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                if (events.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onRequestAuthClearHistory,
                        modifier = Modifier.testTag("history_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.history_clear))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == HistoryFilter.ALL,
                    onClick = { viewModel.setHistoryFilter(HistoryFilter.ALL) },
                    label = { Text(stringResource(R.string.filter_all)) }
                )
                FilterChip(
                    selected = selectedFilter == HistoryFilter.SCREEN_LOCK,
                    onClick = { viewModel.setHistoryFilter(HistoryFilter.SCREEN_LOCK) },
                    label = { Text(stringResource(R.string.filter_screen)) }
                )
                FilterChip(
                    selected = selectedFilter == HistoryFilter.MOVEMENT,
                    onClick = { viewModel.setHistoryFilter(HistoryFilter.MOVEMENT) },
                    label = { Text(stringResource(R.string.filter_motion)) }
                )
                FilterChip(
                    selected = selectedFilter == HistoryFilter.SMARTWATCH,
                    onClick = { viewModel.setHistoryFilter(HistoryFilter.SMARTWATCH) },
                    label = { Text(stringResource(R.string.filter_watch)) }
                )
                FilterChip(
                    selected = selectedFilter == HistoryFilter.ALARMS,
                    onClick = { viewModel.setHistoryFilter(HistoryFilter.ALARMS) },
                    label = { Text(stringResource(R.string.filter_alarm)) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (filteredEvents.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.no_events_yet),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredEvents, key = { it.id }) { event ->
                        HistoryEventCard(event)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEventCard(event: SecurityEventEntity) {
    val isAlert = event.eventType == SecurityEventType.ALARM_STARTED ||
        event.eventType == SecurityEventType.AUTH_FAILED ||
        event.eventType == SecurityEventType.SCREEN_OFF ||
        event.eventType == SecurityEventType.MOVEMENT_ALERT ||
        event.eventType == SecurityEventType.SMARTWATCH_DISCONNECT

    val isPositive = event.eventType == SecurityEventType.ALARM_STOPPED ||
        event.eventType == SecurityEventType.AUTH_SUCCESS ||
        event.eventType == SecurityEventType.MODE_ARMED

    val badgeBg = when {
        isAlert -> AlertRedContainer
        isPositive -> GuardGreenContainer
        else -> SkyContainer
    }
    val badgeTint = when {
        isAlert -> AlertRed
        isPositive -> GuardGreen
        else -> NavyPrimary
    }
    val icon = when (event.eventType) {
        SecurityEventType.SCREEN_OFF, SecurityEventType.LOCK_STATE -> Icons.Outlined.ScreenLockPortrait
        SecurityEventType.MOVEMENT_ALERT -> Icons.Filled.Sensors
        SecurityEventType.SMARTWATCH_DISCONNECT -> Icons.Filled.Watch
        SecurityEventType.ALARM_STARTED -> Icons.Filled.NotificationsActive
        SecurityEventType.ALARM_STOPPED, SecurityEventType.AUTH_SUCCESS -> Icons.Filled.VerifiedUser
        else -> Icons.Filled.Shield
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(22.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(event.title, style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = event.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateFormat.getDateTimeInstance(
                            DateFormat.MEDIUM,
                            DateFormat.SHORT
                        ).format(Date(event.timestamp)),
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    event.authMethod?.let { method ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = method,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
