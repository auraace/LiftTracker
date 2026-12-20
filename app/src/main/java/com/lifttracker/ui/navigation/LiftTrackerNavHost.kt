package com.lifttracker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lifttracker.ui.detail.LiftDetailRoute
import com.lifttracker.ui.home.HomeRoute

object Destinations {
    const val HOME = "home"
    const val LIFT_ID_ARG = "liftId"
    const val LIFT_DETAIL = "lift/{$LIFT_ID_ARG}"
    fun liftDetail(liftId: Long) = "lift/$liftId"
}

@Composable
fun LiftTrackerNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Destinations.HOME) {
        composable(Destinations.HOME) {
            HomeRoute(
                onOpenLift = { liftId ->
                    navController.navigate(Destinations.liftDetail(liftId)) { launchSingleTop = true }
                },
            )
        }
        composable(
            route = Destinations.LIFT_DETAIL,
            arguments = listOf(navArgument(Destinations.LIFT_ID_ARG) { type = NavType.LongType }),
        ) {
            LiftDetailRoute(onBack = { navController.popBackStack() })
        }
    }
}
