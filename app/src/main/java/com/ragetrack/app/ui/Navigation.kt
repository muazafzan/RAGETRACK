package com.ragetrack.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ragetrack.app.ui.screens.HistoryDetailScreen
import com.ragetrack.app.ui.screens.HistoryScreen
import com.ragetrack.app.ui.screens.LeaderboardRideDetailScreen
import com.ragetrack.app.ui.screens.LeaderboardScreen
import com.ragetrack.app.ui.screens.LiveRideScreen
import com.ragetrack.app.ui.screens.LoginScreen
import com.ragetrack.app.ui.screens.SummaryScreen
import com.ragetrack.app.viewmodel.MainViewModel
import java.net.URLDecoder
import java.net.URLEncoder

// Screen route constants
object Routes {
    const val LOGIN   = "login"
    const val LIVE    = "live"
    const val SUMMARY = "summary"
    const val HISTORY = "history"
    const val HISTORY_DETAIL = "history_detail/{rideId}"
    const val LEADERBOARD = "leaderboard/{trackPlaceId}/{trackName}"
    const val LEADERBOARD_RIDE = "leaderboard_ride/{rideId}"

    fun leaderboard(trackPlaceId: String, trackName: String): String {
        val encodedName = URLEncoder.encode(trackName, "UTF-8")
        return "leaderboard/$trackPlaceId/$encodedName"
    }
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
                },
                onLeaderboardClick = { trackPlaceId, trackName ->
                    navController.navigate(Routes.leaderboard(trackPlaceId, trackName))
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
                },
                onViewLeaderboard = { trackPlaceId, trackName ->
                    navController.navigate(Routes.leaderboard(trackPlaceId, trackName))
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

        composable(
            route = Routes.LEADERBOARD,
            arguments = listOf(
                navArgument("trackPlaceId") { type = NavType.StringType },
                navArgument("trackName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val trackPlaceId = backStackEntry.arguments?.getString("trackPlaceId") ?: ""
            val encodedName = backStackEntry.arguments?.getString("trackName") ?: ""
            val trackName = URLDecoder.decode(encodedName, "UTF-8")
            LeaderboardScreen(
                viewModel = viewModel,
                trackPlaceId = trackPlaceId,
                trackName = trackName,
                onBackClick = {
                    navController.popBackStack()
                },
                onRideClick = { rideId ->
                    navController.navigate("leaderboard_ride/$rideId")
                }
            )
        }

        composable(
            route = Routes.LEADERBOARD_RIDE,
            arguments = listOf(
                navArgument("rideId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val rideId = backStackEntry.arguments?.getString("rideId") ?: ""
            LeaderboardRideDetailScreen(
                viewModel = viewModel,
                rideId = rideId,
                onBackClick = {
                    navController.popBackStack()
                }
            )
        }
    }
}