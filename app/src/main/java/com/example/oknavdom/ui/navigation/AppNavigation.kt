package com.example.oknavdom.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.oknavdom.ui.screen.auth.AuthScreen
import com.example.oknavdom.ui.screen.date.DateSelectionScreen
import com.example.oknavdom.ui.screen.routes.RoutesScreen

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Auth.route
    ) {
        composable(Screen.Auth.route) {
            AuthScreen(
                onLoginSuccess = {
                    navController.navigate(Screen.DateSelection.route) {
                        popUpTo(Screen.Auth.route) { inclusive = true }
                    }
                }
            )
        }
        
        composable(Screen.DateSelection.route) {
            DateSelectionScreen(
                onDateSelected = { date ->
                    navController.navigate(Screen.Routes.createRoute(date)) {
                        popUpTo(Screen.DateSelection.route) { inclusive = true }
                    }
                }
            )
        }
        
        composable(
            route = Screen.Routes.route,
            arguments = listOf(
                navArgument("date") {
                    type = NavType.StringType
                }
            )
        ) { backStackEntry ->
            val date = backStackEntry.arguments?.getString("date") ?: ""
            RoutesScreen(
                selectedDate = date,
                onRefresh = {
                    // Обновление маршрутов для выбранной даты
                },
                onLogout = {
                    navController.navigate(Screen.Auth.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onChangeDate = {
                    navController.navigate(Screen.DateSelection.route) {
                        popUpTo(Screen.Routes.createRoute(date)) { inclusive = true }
                    }
                }
            )
        }
    }
}
