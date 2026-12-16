package com.umar.scannertracker.feature.auth.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.umar.scannertracker.feature.auth.data.FakeLoginRepository
import com.umar.scannertracker.feature.auth.data.LoginRepository
import com.umar.scannertracker.feature.auth.data.LoginResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoginEffect {
    data class OpenSetup(val username: String) : LoginEffect
    data class OpenDashboard(val username: String) : LoginEffect
}

class LoginScreenModel(
    private val loginRepository: LoginRepository = FakeLoginRepository()
) : ScreenModel {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<LoginEffect>(capacity = Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    fun onUsernameChange(value: String) {
        _uiState.update {
            it.copy(username = value, usernameError = null, formError = null, dialogMessage = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(password = value, passwordError = null, formError = null, dialogMessage = null)
        }
    }

    fun signIn() {
        val credentials = _uiState.value
        if (credentials.isLoading || credentials.username.isBlank() || credentials.password.isBlank()) return

        screenModelScope.launch {
            _uiState.update { it.copy(isLoading = true, formError = null, dialogMessage = null) }

            try {
                when (loginRepository.signIn(credentials.username, credentials.password)) {
                    LoginResult.AccountNotFound -> showFormError("We couldn't find an account with that username.")
                    LoginResult.DeviceRegistered -> effectChannel.send(LoginEffect.OpenDashboard(credentials.username))
                    LoginResult.DeviceNotRegistered -> showDialog(
                        "Your account was found, but this device isn't registered. Contact your administrator to register it."
                    )
                    LoginResult.SetupNotAllowed -> showDialog(
                        "Your account doesn't have permission to set up this device. Contact your administrator."
                    )
                    LoginResult.SetupAllowed -> effectChannel.send(LoginEffect.OpenSetup(credentials.username))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                showFormError("Sign-in is unavailable right now. Please try again.")
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(dialogMessage = null) }
    }

    private fun showFormError(message: String) {
        _uiState.update { it.copy(formError = message) }
    }

    private fun showDialog(message: String) {
        _uiState.update { it.copy(dialogMessage = message) }
    }
}
