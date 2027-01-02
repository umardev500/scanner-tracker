package com.umar.scannertracker.feature.password_reset.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.umar.scannertracker.feature.password_reset.data.ChangePasswordRepository
import com.umar.scannertracker.feature.password_reset.data.ChangePasswordResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ChangePasswordEffect {
    data object PasswordChangedSuccessfully : ChangePasswordEffect
    data object SessionExpired : ChangePasswordEffect
}

class ChangePasswordScreenModel @Inject constructor(
    private val repository: ChangePasswordRepository
) : ScreenModel {

    private val _uiState = MutableStateFlow(ChangePasswordUiState())
    val uiState: StateFlow<ChangePasswordUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<ChangePasswordEffect>(capacity = Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    fun onCurrentPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                currentPassword = value,
                currentPasswordError = null,
                formError = null
            )
        }
    }

    fun onNewPasswordChange(value: String) {
        _uiState.update { state ->
            val newError = when {
                value.isBlank() -> null
                value.length < MIN_PASSWORD_LENGTH -> "Password must be at least $MIN_PASSWORD_LENGTH characters long"
                else -> null
            }
            val confirmError = when {
                state.confirmPassword.isNotBlank() && value != state.confirmPassword -> "Passwords do not match"
                state.confirmPassword.isNotBlank() && value == state.confirmPassword -> null
                else -> state.confirmPasswordError
            }
            state.copy(
                newPassword = value,
                newPasswordError = newError,
                confirmPasswordError = confirmError,
                formError = null
            )
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { state ->
            val confirmError = when {
                value.isBlank() -> null
                state.newPassword.isNotBlank() && value != state.newPassword -> "Passwords do not match"
                else -> null
            }
            state.copy(
                confirmPassword = value,
                confirmPasswordError = confirmError,
                formError = null
            )
        }
    }

    fun submitPasswordChange() {
        val state = _uiState.value
        val currentError = if (state.currentPassword.isBlank()) "Current password is required" else null
        val newError = when {
            state.newPassword.isBlank() -> "New password is required"
            state.newPassword.length < MIN_PASSWORD_LENGTH -> "Password must be at least $MIN_PASSWORD_LENGTH characters long"
            state.currentPassword == state.newPassword -> "New password must be different from current password"
            else -> null
        }
        val confirmError = when {
            state.confirmPassword.isBlank() -> "Please confirm your new password"
            state.newPassword != state.confirmPassword -> "Passwords do not match"
            else -> null
        }

        if (currentError != null || newError != null || confirmError != null) {
            _uiState.update {
                it.copy(
                    currentPasswordError = currentError,
                    newPasswordError = newError,
                    confirmPasswordError = confirmError
                )
            }
            return
        }

        screenModelScope.launch {
            _uiState.update { it.copy(isLoading = true, formError = null) }
            try {
                when (val result = repository.changePassword(state.currentPassword, state.newPassword)) {
                    ChangePasswordResult.Success -> {
                        _uiState.update { it.copy(isSuccess = true, isLoading = false) }
                        effectChannel.send(ChangePasswordEffect.PasswordChangedSuccessfully)
                    }
                    is ChangePasswordResult.Error -> {
                        _uiState.update { it.copy(formError = result.message, isLoading = false) }
                    }
                    ChangePasswordResult.SessionExpired -> {
                        _uiState.update { it.copy(isLoading = false) }
                        effectChannel.send(ChangePasswordEffect.SessionExpired)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        formError = error.message ?: "Failed to update password. Please try again.",
                        isLoading = false
                    )
                }
            }
        }
    }

    private companion object {
        const val MIN_PASSWORD_LENGTH = 6
    }
}
