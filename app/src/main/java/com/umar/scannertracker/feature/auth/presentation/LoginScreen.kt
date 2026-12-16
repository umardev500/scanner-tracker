package com.umar.scannertracker.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import com.umar.scannertracker.feature.scanner_setup.presentation.ScannerSetupScreen

class LoginScreen : Screen {
    @Composable
    override fun Content() {
        val screenModel = rememberScreenModel { LoginScreenModel() }
        val uiState by screenModel.uiState.collectAsState()
        val navigation = LocalNavigator.currentOrThrow

        LaunchedEffect(uiState.shouldNavigateToSetup) {
            if (uiState.shouldNavigateToSetup) {
                screenModel.onSetupNavigationHandled()
                navigation.push(ScannerSetupScreen(uiState.username))
            }
        }

        LaunchedEffect(uiState.shouldNavigateToDashboard) {
            if (uiState.shouldNavigateToDashboard) {
                val username = uiState.username
                screenModel.onDashboardNavigationHandled()
                navigation.replaceAll(DashboardScreen(username))
            }
        }

        LoginContent(
            uiState = uiState,
            onUsernameChange = screenModel::onUsernameChange,
            onPasswordChange = screenModel::onPasswordChange,
            onSignInClick = screenModel::signIn,
            onForgotPasswordClick = {
                // Handle forgot password action here
            }
        )

        uiState.dialogMessage?.let { message ->
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = screenModel::dismissDialog,
                title = { Text("Sign-in status") },
                text = { Text(message) },
                confirmButton = {
                    TextButton(onClick = screenModel::dismissDialog) {
                        Text("OK")
                    }
                }
            )
        }
    }
}
