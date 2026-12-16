package com.umar.scannertracker.feature.auth.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginScreenModel : ScreenModel {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onUsernameChange(value: String) {
        _uiState.update {
            it.copy(
                username = value,
                usernameError = null,
                formError = null,
                shouldNavigateToSetup = false,
                shouldNavigateToDashboard = false,
                dialogMessage = null
            )
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                formError = null,
                shouldNavigateToSetup = false,
                shouldNavigateToDashboard = false,
                dialogMessage = null
            )
        }
    }

    fun signIn() {
        if (_uiState.value.isLoading) return

        screenModelScope.launch {
            val credentials = _uiState.value
            _uiState.update {
                it.copy(
                    isLoading = true,
                    formError = null,
                    shouldNavigateToSetup = false,
                    shouldNavigateToDashboard = false,
                    dialogMessage = null
                )
            }
            delay(700L)

            when (credentials.username.trim().lowercase()) {
                "notfound" -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        formError = "We couldn't find an account with that username."
                    )
                }

                "registered" -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        shouldNavigateToDashboard = true
                    )
                }

                "blocked" -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        dialogMessage = "Your account doesn't have access to set up devices. Contact your administrator."
                    )
                }

                "unauthorized" -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        dialogMessage = "Your account doesn't have permission to register this device. Contact your administrator."
                    )
                }

                "unregistered" -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        dialogMessage = "Your account was found, but this device isn't registered. Contact your administrator to register it."
                    )
                }

                "setup", "eligible" -> _uiState.update {
                    it.copy(isLoading = false, shouldNavigateToSetup = true)
                }

                else -> _uiState.update {
                    it.copy(isLoading = false, shouldNavigateToSetup = true)
                }
            }
        }
    }

    fun onSetupNavigationHandled() {
        _uiState.update { it.copy(shouldNavigateToSetup = false) }
    }

    fun onDashboardNavigationHandled() {
        _uiState.update { it.copy(shouldNavigateToDashboard = false) }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(dialogMessage = null) }
    }
}
