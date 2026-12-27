package com.gpsalarm.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

object Routes {
    const val ALARM_LIST = "alarm_list"
    const val DIAGNOSTICS = "diagnostics"
}

@Composable
fun GpsAlarmNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(
        navController = navController,
        startDestination = Routes.ALARM_LIST,
        // A subtle horizontal push/pop rather than the default instant swap — "forward" screens
        // (Diagnostics) slide in from the right, and back undoes it symmetrically.
        enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 5 } },
        exitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 5 } },
        popEnterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(220)) { -it / 5 } },
        popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 5 } },
    ) {
        composable(Routes.ALARM_LIST) {
            AlarmListScreen(
                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
            )
        }
        composable(Routes.DIAGNOSTICS) {
            DiagnosticsScreen(onBack = { navController.popBackStack() })
        }
    }
}
