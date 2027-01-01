package com.autodiag.pro.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import com.autodiag.pro.R
import com.autodiag.pro.ui.dashboard.DashboardScreen
import com.autodiag.pro.ui.diagnostics.DiagnosticsScreen
import com.autodiag.pro.ui.history.HistoryScreen
import com.autodiag.pro.ui.livedata.LiveDataScreen
import com.autodiag.pro.ui.settings.SettingsScreen
import com.autodiag.pro.ui.settings.UpdateScreen
import com.autodiag.pro.viewmodel.MainViewModel

sealed class Screen(val route: String, val titleResId: Int, val icon: ImageVector) {
    object Dashboard : Screen("dashboard", R.string.nav_dashboard, Icons.Default.Dashboard)
    object Diagnostics : Screen("diagnostics", R.string.nav_diagnostics, Icons.Default.Build)
    object LiveData : Screen("livedata", R.string.nav_livedata, Icons.Default.Sensors)
    object History : Screen("history", R.string.nav_history, Icons.Default.History)
    object Settings : Screen("settings", R.string.nav_settings, Icons.Default.Settings)
}

@Composable
fun MainScreen(viewModel: MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel()) {
    val navController = rememberNavController()
    val items = listOf(
        Screen.Dashboard,
        Screen.Diagnostics,
        Screen.LiveData,
        Screen.History,
        Screen.Settings
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route
                items.forEach { screen ->
                    val title = stringResource(screen.titleResId)
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = title) },
                        label = { Text(title, fontSize = 10.sp, maxLines = 1) },
                        selected = currentRoute == screen.route,
                        onClick = {
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            NavHost(navController = navController, startDestination = Screen.Dashboard.route) {
                composable(Screen.Dashboard.route) { DashboardScreen(viewModel) }
                composable(Screen.Diagnostics.route) { DiagnosticsScreen(viewModel) }
                composable(Screen.LiveData.route) { LiveDataScreen(viewModel) }
                composable(Screen.History.route) { HistoryScreen(viewModel) }
                composable(Screen.Settings.route) { SettingsScreen(viewModel, onNavigateToUpdate = { navController.navigate("update") }) }
                composable("update") { UpdateScreen { navController.popBackStack() } }
            }
        }
    }
}
