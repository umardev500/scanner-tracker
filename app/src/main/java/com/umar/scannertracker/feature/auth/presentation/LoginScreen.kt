package com.umar.scannertracker.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import cafe.adriel.voyager.core.registry.ScreenRegistry
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.navigation.ScreenFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class LoginScreen : Screen {
    @Composable
    override fun Content() {
        var uiState by remember { mutableStateOf(LoginUiState()) }
        val scope = rememberCoroutineScope()
        val navigation = LocalNavigator.currentOrThrow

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
                if (uiState.isLoading) return@LoginContent
                scope.launch {
                    uiState = uiState.copy(isLoading = true, formError = null)
                    delay(2_000L)
                    uiState = uiState.copy(isLoading = false)
                    navigation.push(ScreenRegistry.get(ScreenFactory.Setup))
                }

            },
            onForgotPasswordClick = {
                // Handle forgot password action here
            }
        )
    }
}
