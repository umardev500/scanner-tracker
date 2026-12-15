package com.umar.scannertracker.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cafe.adriel.voyager.core.screen.Screen

class LoginScreen : Screen {
    @Composable
    override fun Content() {
        var uiState by remember { mutableStateOf(LoginUiState()) }

        LoginContent(
            uiState = uiState,
            onUsernameChange = { newUsername ->
                uiState = uiState.copy(
                    username = newUsername,
                    usernameError = null,
                    formError = null
                )
            },
            onPasswordChange = { newPassword ->
                uiState = uiState.copy(
                    password = newPassword,
                    passwordError = null,
                    formError = null
                )
            },
            onSignInClick = {
                // Connect your real login action / ViewModel here
                uiState = uiState.copy(isLoading = true)
            },
            onForgotPasswordClick = {
                // Handle forgot password action here
            }
        )
    }
}
