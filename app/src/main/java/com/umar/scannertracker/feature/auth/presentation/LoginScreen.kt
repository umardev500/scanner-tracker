package com.umar.scannertracker.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.registry.ScreenRegistry
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.navigation.ScreenFactory

class LoginScreen : Screen {
    @Composable
    override fun Content() {
        val screenModel = rememberScreenModel { LoginScreenModel() }
        val uiState by screenModel.uiState.collectAsState()
        val navigation = LocalNavigator.currentOrThrow

        LaunchedEffect(uiState.shouldNavigateToSetup) {
            if (uiState.shouldNavigateToSetup) {
                screenModel.onSetupNavigationHandled()
                navigation.push(ScreenRegistry.get(ScreenFactory.Setup))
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
