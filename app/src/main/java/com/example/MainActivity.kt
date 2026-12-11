package com.example

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.SecurityMode
import com.example.ui.GuardViewModel
import com.example.ui.components.OwnerAuthDialog
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.history.HistoryScreen
import com.example.ui.modes.ModesScreen
import com.example.ui.navigation.GuardRoutes
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.TroubleshootingScreen
import com.example.ui.theme.WaqasPhoneGuardTheme
import java.util.Locale

private sealed class PendingAuthAction {
    data object DisarmAll : PendingAuthAction()
    data class DisarmMode(val mode: SecurityMode) : PendingAuthAction()
    data object StopAlarm : PendingAuthAction()
    data object ClearHistory : PendingAuthAction()
    data class Custom(val subtitle: String, val block: () -> Unit) : PendingAuthAction()
}

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

class MainActivity : FragmentActivity() {

    private val viewModel: GuardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            remember(settings.languageCode) {
                applyActivityLocale(this@MainActivity, settings.languageCode)
                true
            }
            val layoutDirection = if (settings.languageCode == "ur") {
                LayoutDirection.Rtl
            } else {
                LayoutDirection.Ltr
            }

            key(settings.languageCode) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides layoutDirection
                ) {
                    WaqasPhoneGuardTheme {
                        if (!settings.onboardingComplete) {
                            OnboardingScreen(
                                viewModel = viewModel,
                                onOnboardingFinished = { }
                            )
                        } else {
                            WaqasGuardMainShell(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshBiometricCapabilities()
    }
}

@Suppress("DEPRECATION")
private fun applyActivityLocale(activity: FragmentActivity, languageCode: String) {
    runCatching {
        val locale = Locale(languageCode)
        val res = activity.resources
        val config = Configuration(res.configuration)
        val currentLocale = config.locales.get(0)
        if (currentLocale?.language != locale.language) {
            Locale.setDefault(locale)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            res.updateConfiguration(config, res.displayMetrics)
        }
    }
}

@Composable
private fun WaqasGuardMainShell(viewModel: GuardViewModel) {
    val navController = rememberNavController()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bioStatus by viewModel.biometricStatus.collectAsStateWithLifecycle()
    val lockoutSec by viewModel.lockoutRemainingSec.collectAsStateWithLifecycle()

    var pendingAuth by remember { mutableStateOf<PendingAuthAction?>(null) }

    val tabs = listOf(
        NavTab(
            route = GuardRoutes.ROUTE_DASHBOARD,
            labelRes = R.string.nav_dashboard,
            selectedIcon = Icons.Filled.Shield,
            unselectedIcon = Icons.Outlined.Shield,
            testTag = "nav_tab_dashboard"
        ),
        NavTab(
            route = GuardRoutes.ROUTE_MODES,
            labelRes = R.string.nav_modes,
            selectedIcon = Icons.Filled.Security,
            unselectedIcon = Icons.Outlined.Security,
            testTag = "nav_tab_modes"
        ),
        NavTab(
            route = GuardRoutes.ROUTE_HISTORY,
            labelRes = R.string.nav_history,
            selectedIcon = Icons.Filled.History,
            unselectedIcon = Icons.Outlined.History,
            testTag = "nav_tab_history"
        ),
        NavTab(
            route = GuardRoutes.ROUTE_SETTINGS,
            labelRes = R.string.nav_settings,
            selectedIcon = Icons.Filled.Settings,
            unselectedIcon = Icons.Outlined.Settings,
            testTag = "nav_tab_settings"
        )
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showChrome = currentDestination?.route != GuardRoutes.ROUTE_TROUBLESHOOTING

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showChrome && !useNavRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useNavRail) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = GuardRoutes.ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(GuardRoutes.ROUTE_DASHBOARD) {
                        DashboardScreen(
                            viewModel = viewModel,
                            onRequestAuthForDisarmAll = { pendingAuth = PendingAuthAction.DisarmAll },
                            onRequestAuthForDisarmMode = { mode ->
                                pendingAuth = PendingAuthAction.DisarmMode(mode)
                            },
                            onRequestAuthForStopAlarm = { pendingAuth = PendingAuthAction.StopAlarm },
                            onOpenModes = { navController.navigate(GuardRoutes.ROUTE_MODES) },
                            onOpenHistory = { navController.navigate(GuardRoutes.ROUTE_HISTORY) }
                        )
                    }

                    composable(GuardRoutes.ROUTE_MODES) {
                        ModesScreen(
                            viewModel = viewModel,
                            onRequestAuthForDisarmMode = { mode ->
                                pendingAuth = PendingAuthAction.DisarmMode(mode)
                            }
                        )
                    }

                    composable(GuardRoutes.ROUTE_HISTORY) {
                        HistoryScreen(
                            viewModel = viewModel,
                            onRequestAuthClearHistory = { pendingAuth = PendingAuthAction.ClearHistory }
                        )
                    }

                    composable(GuardRoutes.ROUTE_SETTINGS) {
                        SettingsScreen(
                            viewModel = viewModel,
                            onRequestAuthThen = { action ->
                                pendingAuth = PendingAuthAction.Custom(
                                    subtitle = "Verify owner identity to update security credentials",
                                    block = action
                                )
                            },
                            onOpenTroubleshooting = {
                                navController.navigate(GuardRoutes.ROUTE_TROUBLESHOOTING)
                            }
                        )
                    }

                    composable(GuardRoutes.ROUTE_TROUBLESHOOTING) {
                        TroubleshootingScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    pendingAuth?.let { action ->
        val subtitle = when (action) {
            is PendingAuthAction.DisarmAll -> "Verify owner identity to disarm all protection modes"
            is PendingAuthAction.DisarmMode -> "Verify owner identity to disarm protection mode"
            is PendingAuthAction.StopAlarm -> "Verify owner identity to silence the active siren"
            is PendingAuthAction.ClearHistory -> "Verify owner identity to clear security event logs"
            is PendingAuthAction.Custom -> action.subtitle
        }
        OwnerAuthDialog(
            title = stringResource(R.string.auth_required_title),
            subtitle = subtitle,
            settings = settings,
            biometricStatus = bioStatus,
            lockoutRemainingSec = lockoutSec,
            onVerifyPin = { pin -> viewModel.verifyPin(pin) },
            onVerifyRecovery = { rec, newPin ->
                viewModel.verifyRecoveryCodeAndResetPin(rec, newPin)
            },
            onBiometricSuccess = { viewModel.recordBiometricAuthSuccess() },
            onAuthenticated = { method ->
                when (action) {
                    is PendingAuthAction.DisarmAll -> viewModel.disarmAllAuthenticated(method)
                    is PendingAuthAction.DisarmMode -> viewModel.disarmModeAuthenticated(action.mode, method)
                    is PendingAuthAction.StopAlarm -> viewModel.stopAlarmAuthenticated(method)
                    is PendingAuthAction.ClearHistory -> viewModel.clearHistoryAuthenticated(method)
                    is PendingAuthAction.Custom -> action.block()
                }
                pendingAuth = null
            },
            onDismiss = { pendingAuth = null }
        )
    }
}
