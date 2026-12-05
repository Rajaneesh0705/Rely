package com.rely.app.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rely.app.data.RelyColorPalette
import com.rely.app.data.ThemeMode
import com.rely.app.ui.RelyController
import com.rely.app.ui.components.RelyCelebrationOverlay
import com.rely.app.ui.screens.CircleScreen
import com.rely.app.ui.screens.CompatibilityScreen
import com.rely.app.ui.screens.FocusTabScreen
import com.rely.app.ui.screens.HomeScreen
import com.rely.app.ui.screens.InsightsScreen
import com.rely.app.ui.screens.LimitsScreen
import com.rely.app.ui.screens.OnboardingDialog
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelyMotion

enum class RelyTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Outlined.Home),
    FOCUS("focus", "Focus", Icons.Outlined.Timer),
    LIMITS("limits", "Limits", Icons.Outlined.HourglassTop),
    CIRCLE("circle", "Friends", Icons.Outlined.Groups),
    INSIGHTS("insights", "Usage", Icons.Outlined.BarChart)
}

@Composable
fun RelyShell(
    themeMode: ThemeMode,
    colorPalette: RelyColorPalette = RelyColorPalette.ARCTIC,
    controller: RelyController,
    nowMs: Long,
    requestedTab: String? = null,
    onConsumeRequestedTab: () -> Unit = {},
    pendingInviteCode: String? = null,
    onConsumePendingInviteCode: () -> Unit = {},
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectPalette: (RelyColorPalette) -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: RelyTab.HOME.route
    val palette = LocalRelyPalette.current
    val hasActiveSession = controller.activeSession != null
    val isFullScreenFocus = hasActiveSession && currentRoute == RelyTab.FOCUS.route

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(requestedTab) {
        if (!requestedTab.isNullOrBlank()) {
            val validRoute = RelyTab.entries.firstOrNull { it.route == requestedTab }?.route
            if (validRoute != null) {
                navigateTo(validRoute)
            }
            onConsumeRequestedTab()
        }
    }

    Scaffold(
        containerColor = palette.canvas,
        bottomBar = {
            if (!isFullScreenFocus) {
                Column {
                    HorizontalDivider(color = palette.hairlineBorder, thickness = 1.dp)
                    NavigationBar(
                        containerColor = palette.surface,
                        tonalElevation = 0.dp
                    ) {
                        RelyTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.accentRocket,
                                    selectedTextColor = palette.accentRocket,
                                    indicatorColor = palette.surfaceFold,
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
        val reducedMotion = RelyMotion.isReducedMotion()
        val animMs = if (reducedMotion) 0 else 220
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NavHost(
                navController = navController,
                startDestination = RelyTab.HOME.route,
                enterTransition = {
                    if (reducedMotion) EnterTransition.None
                    else fadeIn(tween(animMs)) + slideInHorizontally(tween(animMs)) { it / 16 }
                },
                exitTransition = {
                    if (reducedMotion) ExitTransition.None
                    else fadeOut(tween(animMs)) + slideOutHorizontally(tween(animMs)) { -it / 16 }
                },
                popEnterTransition = {
                    if (reducedMotion) EnterTransition.None
                    else fadeIn(tween(animMs)) + slideInHorizontally(tween(animMs)) { -it / 16 }
                },
                popExitTransition = {
                    if (reducedMotion) ExitTransition.None
                    else fadeOut(tween(animMs)) + slideOutHorizontally(tween(animMs)) { it / 16 }
                }
            ) {
            composable(RelyTab.HOME.route) {
                HomeScreen(
                    themeMode = themeMode,
                    controller = controller,
                    nowMs = nowMs,
                    onSelectTheme = onSelectTheme,
                    onOpenFocusTab = { navigateTo(RelyTab.FOCUS.route) },
                    onNavigateTab = { route -> navigateTo(route) },
                    onOpenCompatibility = { navController.navigate("compatibility") }
                )
            }
            composable(RelyTab.FOCUS.route) {
                FocusTabScreen(
                    controller = controller,
                    nowMs = nowMs,
                    onNavigateHome = { navigateTo(RelyTab.HOME.route) }
                )
            }
            composable(RelyTab.LIMITS.route) {
                LimitsScreen(
                    controller = controller,
                    onNavigateHome = { navigateTo(RelyTab.HOME.route) },
                    onOpenCompatibility = { navController.navigate("compatibility") }
                )
            }
            composable("compatibility") {
                CompatibilityScreen(
                    controller = controller,
                    selectedPalette = colorPalette,
                    onSelectPalette = onSelectPalette,
                    onReopenSetup = { controller.reopenOnboarding() },
                    onBack = { navController.popBackStack() },
                    onNavigateHome = { navigateTo(RelyTab.HOME.route) }
                )
            }
            composable(RelyTab.CIRCLE.route) {
                CircleScreen(
                    controller = controller,
                    pendingInviteCode = pendingInviteCode,
                    onConsumePendingInviteCode = onConsumePendingInviteCode,
                    onNavigateHome = { navigateTo(RelyTab.HOME.route) }
                )
            }
            composable(RelyTab.INSIGHTS.route) {
                InsightsScreen(
                    controller = controller,
                    onNavigateHome = { navigateTo(RelyTab.HOME.route) }
                )
            }
        }
            RelyCelebrationOverlay(
                launchTrigger = controller.focusLaunchTrigger,
                celebrateTrigger = controller.celebrateTrigger
            )
        }
    }

    if (!controller.hasCompletedOnboarding) {
        OnboardingDialog(
            controller = controller,
            onDismiss = { controller.completeOnboarding() }
        )
    }
}
