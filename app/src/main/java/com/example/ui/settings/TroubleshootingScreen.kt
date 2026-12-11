package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.GuardViewModel
import com.example.ui.theme.GuardGreen
import com.example.ui.theme.NavyPrimary

@Composable
fun TroubleshootingScreen(
    viewModel: GuardViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val batteryExempt = viewModel.isBatteryOptimizationIgnored()

    BackHandler { onBack() }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.troubleshooting_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = NavyPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Battery Optimization Status", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = if (batteryExempt) {
                                "Unrestricted: Android battery optimization is disabled for Waqas Guard."
                            } else {
                                "Optimized: Android may restrict background sensors or delay screen-off alarms during deep Doze."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (batteryExempt) GuardGreen else MaterialTheme.colorScheme.error
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Set Unrestricted")
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("App Info")
                            }
                        }
                    }
                }
            }

            item {
                InfoSection(
                    title = "Manufacturer Battery Restrictions (OEM Guide)",
                    body = "• Samsung One UI: Settings → Apps → Waqas Guard → Battery → Unrestricted. Remove from Deep Sleeping Apps.\n" +
                        "• Xiaomi / Redmi / POCO (MIUI / HyperOS): Enable Autostart and set Battery Saver to 'No restrictions'.\n" +
                        "• Oppo / Realme / OnePlus: Enable 'Allow background activity' and lock app in Recents.\n" +
                        "• Vivo / Tecno / Infinix: Allow High Background Power Consumption in iManager / Phone Master."
                )
            }

            item {
                InfoSection(
                    title = "Android Platform Security Boundaries",
                    body = "• Power Button & Shutdown: Android does not permit third-party apps to intercept physical power button presses before the OS locks/powers off, nor can an app play audio if the device is powered off.\n" +
                        "• Screen-Off Detection: Works via Foreground Service + ACTION_SCREEN_OFF / Keyguard callbacks while the OS allows the service to run.\n" +
                        "• Post-Reboot Protection: Android 14+ restricts certain foreground services from launching directly on BOOT_COMPLETED; Waqas Guard posts a high-priority resume notification after reboot when enabled."
                )
            }
        }
    }
}

@Composable
private fun InfoSection(title: String, body: String) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = NavyPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
