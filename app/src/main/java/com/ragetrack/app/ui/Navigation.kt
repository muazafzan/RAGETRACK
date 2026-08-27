package com.ragetrack.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ragetrack.app.ui.screens.HistoryDetailScreen
import com.ragetrack.app.ui.screens.HistoryScreen
import com.ragetrack.app.ui.screens.LiveRideScreen
import com.ragetrack.app.ui.screens.LoginScreen
import com.ragetrack.app.ui.screens.SummaryScreen
import com.ragetrack.app.viewmodel.MainViewModel

// Screen route constants
object Routes {
    const val LOGIN   = "login"
    const val LIVE    = "live"
    const val SUMMARY = "summary"
    const val HISTORY = "history"
    const val HISTORY_DETAIL = "history_detail/{rideId}"
}

@Composable
fun RagetrackNavigation(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()

    NavHost(
        navController = navController,
        startDestination = if (isLoggedIn) Routes.LIVE else Routes.LOGIN
    ) {
        composable(Routes.LOGIN) {
            LoginScreen(
                viewModel    = viewModel,
                onLoginSuccess = {
                    navController.navigate(Routes.LIVE) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.LIVE) {
            LiveRideScreen(
                viewModel = viewModel,
                onRideCompleted = {
                    navController.navigate(Routes.SUMMARY)
                },
                onHistoryClick = {
                    navController.navigate(Routes.HISTORY)
                }
            )
        }

        composable(Routes.SUMMARY) {
            SummaryScreen(
                viewModel = viewModel,
                onBackClick = {
                    viewModel.clearLastRide()
                    navController.navigate(Routes.LIVE) {
                        popUpTo(Routes.SUMMARY) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.HISTORY) {
            HistoryScreen(
                viewModel = viewModel,
                onRideClick = { rideId ->
                    navController.navigate("history_detail/$rideId")
                },
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.HISTORY_DETAIL) { backStackEntry ->
            val rideId = backStackEntry.arguments?.getString("rideId") ?: ""
            HistoryDetailScreen(
                viewModel  = viewModel,
                rideId     = rideId,
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }
    }
}

