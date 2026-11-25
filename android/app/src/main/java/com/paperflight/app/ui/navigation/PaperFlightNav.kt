package com.paperflight.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.paperflight.app.data.ThemeMode
import com.paperflight.app.ui.PaperFlightController
import com.paperflight.app.ui.screens.CircleScreen
import com.paperflight.app.ui.screens.FocusTabScreen
import com.paperflight.app.ui.screens.HomeScreen
import com.paperflight.app.ui.screens.InsightsScreen
import com.paperflight.app.ui.screens.LimitsScreen
import com.paperflight.app.ui.screens.PlaceholderScreen
import com.paperflight.app.ui.theme.LocalPaperPalette

enum class PaperTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Outlined.Home),
    FOCUS("focus", "Focus", Icons.Outlined.Timer),
    LIMITS("limits", "Limits", Icons.Outlined.HourglassTop),
    CIRCLE("circle", "Circle", Icons.Outlined.Groups),
    INSIGHTS("insights", "Insights", Icons.Outlined.BarChart)
}

@Composable
fun PaperFlightShell(
    themeMode: ThemeMode,
    controller: PaperFlightController,
    nowMs: Long,
    requestedTab: String? = null,
    onConsumeRequestedTab: () -> Unit = {},
    onSelectTheme: (ThemeMode) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: PaperTab.HOME.route
    val palette = LocalPaperPalette.current
    val hasActiveSession = controller.activeSession != null

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(requestedTab, hasActiveSession) {
        if (!requestedTab.isNullOrBlank() && !hasActiveSession) {
            val validRoute = PaperTab.entries.firstOrNull { it.route == requestedTab }?.route
            if (validRoute != null) {
                navigateTo(validRoute)
            }
            onConsumeRequestedTab()
        }
    }

    Scaffold(
        containerColor = palette.paperCanvas,
        bottomBar = {
            if (!hasActiveSession) {
                Column {
                    HorizontalDivider(color = palette.hairlineBorder, thickness = 1.dp)
                    NavigationBar(
                        containerColor = palette.paperSheet,
                        tonalElevation = 0.dp
                    ) {
                        PaperTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                                label = { Text(text = tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.accentRocket,
                                    selectedTextColor = palette.accentRocket,
                                    indicatorColor = palette.paperFold,
                                    unselectedIconColor = palette.inkMuted,
                                    unselectedTextColor = palette.inkMuted
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (hasActiveSession) {
            FocusTabScreen(
                controller = controller,
                nowMs = nowMs,
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            NavHost(
                navController = navController,
                startDestination = PaperTab.HOME.route,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(PaperTab.HOME.route) {
                    HomeScreen(
                        themeMode = themeMode,
                        controller = controller,
                        onSelectTheme = onSelectTheme,
                        onOpenFocusTab = { navigateTo(PaperTab.FOCUS.route) },
                        onNavigateTab = { route -> navigateTo(route) }
                    )
                }
                composable(PaperTab.FOCUS.route) {
                    FocusTabScreen(
                        controller = controller,
                        nowMs = nowMs
                    )
                }
                composable(PaperTab.LIMITS.route) {
                    LimitsScreen(controller = controller)
                }
                composable(PaperTab.CIRCLE.route) {
                    CircleScreen(controller = controller)
                }
                composable(PaperTab.INSIGHTS.route) {
                    InsightsScreen(controller = controller)
                }
            }
        }
    }
}
