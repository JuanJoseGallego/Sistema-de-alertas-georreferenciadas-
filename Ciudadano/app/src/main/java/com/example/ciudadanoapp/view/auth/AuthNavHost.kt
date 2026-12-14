package com.example.ciudadanoapp.view.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ciudadanoapp.view.alert.AlertDetailsScreen
import com.example.ciudadanoapp.view.alert.EmergencySelectionScreen
import com.example.ciudadanoapp.view.alert.QuadrantsScreen
import com.example.ciudadanoapp.viewmodel.AlertSessionViewModel
import com.example.ciudadanoapp.viewmodel.AuthViewModel
import com.example.ciudadanoapp.util.openPhoneDialer



object AuthRoutes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val EMERGENCY_SELECTION = "emergency_selection"
    const val ALERT_DETAILS = "alert_details"
    const val QUADRANTS = "quadrants"

}

@Composable
fun AuthNavHost() {
    val navController = rememberNavController()

    // ViewModel COMPARTIDO entre EmergencySelectionScreen y AlertDetailsScreen.
    // Se crea una sola vez aquí (vive mientras AuthNavHost esté en composición)
    // para que el tipo de emergencia y la ubicación capturados en la primera
    // pantalla sigan disponibles cuando el usuario complete la segunda.
    val context = LocalContext.current
    val alertSessionViewModel: AlertSessionViewModel = viewModel(
        factory = AlertSessionViewModel.Factory(context)
    )
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.Factory(context)
    )
    val startDestination = if (authViewModel.hasStoredSession()) {
        AuthRoutes.EMERGENCY_SELECTION
    } else {
        AuthRoutes.LOGIN
    }

    val sessionExpired by alertSessionViewModel.sessionExpired.collectAsState()

    fun navigateToLoginClearingStack() {
        navController.navigate(AuthRoutes.LOGIN) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun logoutAndGoToLogin() {
        authViewModel.logout()
        alertSessionViewModel.clearAlertSession()
        navigateToLoginClearingStack()
    }

    LaunchedEffect(sessionExpired) {
        if (sessionExpired) {
            authViewModel.notifySessionExpired()
            alertSessionViewModel.clearAlertSession()
            navigateToLoginClearingStack()
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {

        // -------------------------
        // LOGIN
        // -------------------------
        composable(AuthRoutes.LOGIN) {
            LoginScreen(
                authViewModel = authViewModel,
                onNavigateToRegister = {
                    authViewModel.resetRegisterState()
                    navController.navigate(AuthRoutes.REGISTER)
                },
                onLoginSuccess = {
                    navController.navigate(AuthRoutes.EMERGENCY_SELECTION) {
                        popUpTo(AuthRoutes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        // -------------------------
        // REGISTRO
        // -------------------------
        composable(AuthRoutes.REGISTER) {
            RegisterScreen(
                authViewModel = authViewModel,
                onNavigateToLogin = {
                    authViewModel.resetRegisterState()
                    navController.popBackStack()
                }
            )
        }


        // -------------------------
        // SELECCIÓN DE EMERGENCIA
        // -------------------------
        composable(AuthRoutes.EMERGENCY_SELECTION) {
            EmergencySelectionScreen(
                alertSessionViewModel = alertSessionViewModel,
                onSendAlert = { emergency ->
                    navController.navigate(AuthRoutes.ALERT_DETAILS)
                },
                onViewQuadrants = {
                    navController.navigate(AuthRoutes.QUADRANTS)
                },
                onLogout = { logoutAndGoToLogin() }
            )
        }
        composable(AuthRoutes.QUADRANTS) {
            QuadrantsScreen(
                onBack = {
                    navController.popBackStack()
                },
                onLogout = { logoutAndGoToLogin() },
                onCallQuadrant = { quadrant ->
                    openPhoneDialer(
                        context = context,
                        phone = quadrant.phone
                    )
                }
            )
        }

        composable(AuthRoutes.ALERT_DETAILS) {
            AlertDetailsScreen(
                alertSessionViewModel = alertSessionViewModel,
                onBack = {
                    navController.popBackStack()
                },
                onLogout = { logoutAndGoToLogin() },
                onSendData = {
                    // El estado Success ya se refleja en la propia pantalla.
                    // Navegación posterior (si se desea) se agrega después.
                }
            )
        }
    }
}
