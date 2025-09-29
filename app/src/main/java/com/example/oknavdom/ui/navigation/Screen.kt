package com.example.oknavdom.ui.navigation

sealed class Screen(val route: String) {
    object Auth : Screen("auth")
    object DateSelection : Screen("date_selection")
    object Routes : Screen("routes/{date}") {
        fun createRoute(date: String) = "routes/$date"
    }
}
