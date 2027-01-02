package com.umar.scannertracker.feature.auth.presentation

import android.util.Log
import cafe.adriel.voyager.hilt.ScreenModelFactory
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.umar.scannertracker.feature.auth.data.SessionManager
import com.umar.scannertracker.feature.auth.data.AuthUserStore
import com.umar.scannertracker.feature.auth.data.LoginRepository
import com.umar.scannertracker.feature.auth.data.LoginResult
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import com.umar.scannertracker.feature.auth.model.AuthUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface LoginEffect {
    data class OpenDashboard(
        val displayName: String,
        val lookupError: String? = null
    ) : LoginEffect

    data class OpenMustChangePassword(
        val displayName: String
    ) : LoginEffect
}

class LoginScreenModel @AssistedInject constructor(
    private val loginRepository: LoginRepository,
    private val sessionManager: SessionManager,
    private val userStore: AuthUserStore,
    private val scannerStore: ScannerSetupStore,
    @Assisted private val androidId: String?
) : ScreenModel {
    @AssistedFactory
    interface Factory : ScreenModelFactory {
        fun create(androidId: String?): LoginScreenModel
    }
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<LoginEffect>(capacity = Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    init {
        screenModelScope.launch {
            try {
                val session = coroutineScope {
                    val sessionRead = async { sessionManager.currentSession() }
                    delay(MIN_SESSION_CHECK_DISPLAY_MS)
                    sessionRead.await()
                }
                if (session != null) {
                    var lookupError: String? = null
                    try {
                        loginRepository.findRegisteredScanner(
                            androidId = androidId,
                            accessToken = session.accessToken
                        ).also { scanner ->
                            if (scanner == null) scannerStore.clear() else scannerStore.save(scanner)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Log.e(
                            LOG_TAG,
                            "Scanner lookup failed during session restore: ${error.javaClass.simpleName}: ${error.message}",
                            error
                        )
                        lookupError = error.message ?: "Couldn't verify this device. Please try again."
                    }
                    val displayName = userStore.get()?.dashboardName ?: session.username
                    effectChannel.send(LoginEffect.OpenDashboard(displayName, lookupError))
                } else {
                    finishSessionRestore()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the saved session if the refresh service is temporarily unavailable.
                finishSessionRestore()
            }
        }
    }

    fun onUsernameChange(value: String) {
        _uiState.update {
            it.copy(username = value, usernameError = null, formError = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(password = value, passwordError = null, formError = null)
        }
    }

    fun signIn() {
        val credentials = _uiState.value
        if (credentials.isRestoringSession || credentials.isLoading ||
            credentials.username.isBlank() || credentials.password.isBlank()
        ) return

        screenModelScope.launch {
            _uiState.update { it.copy(isLoading = true, formError = null) }

            try {
                when (val result = loginRepository.signIn(
                    credentials.username,
                    credentials.password,
                    androidId
                )) {
                    is LoginResult.DeviceRegistered -> {
                        scannerStore.save(result.scanner)
                        val displayName = result.user.dashboardNameOr(credentials.username)
                        if (result.mustChangePassword) {
                            effectChannel.send(LoginEffect.OpenMustChangePassword(displayName))
                        } else {
                            effectChannel.send(LoginEffect.OpenDashboard(displayName))
                        }
                    }
                    is LoginResult.DeviceNotRegistered -> {
                        scannerStore.clear()
                        val displayName = result.user.dashboardNameOr(credentials.username)
                        if (result.mustChangePassword) {
                            effectChannel.send(LoginEffect.OpenMustChangePassword(displayName))
                        } else {
                            effectChannel.send(LoginEffect.OpenDashboard(displayName))
                        }
                    }
                    is LoginResult.DeviceLookupFailed -> {
                        scannerStore.clear()
                        val displayName = result.user.dashboardNameOr(credentials.username)
                        if (result.mustChangePassword) {
                            effectChannel.send(LoginEffect.OpenMustChangePassword(displayName))
                        } else {
                            effectChannel.send(
                                LoginEffect.OpenDashboard(
                                    displayName = displayName,
                                    lookupError = result.message
                                )
                            )
                        }
                    }
                    LoginResult.InvalidCredentials -> showFormError("The username or password is incorrect.")
                    LoginResult.ServiceUnavailable -> showFormError(
                        "We couldn't sign you in right now. Check your connection and try again."
                    )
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

    fun logout() {
        if (_uiState.value.isLoading) return

        screenModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val token = sessionManager.currentSession()?.accessToken
                loginRepository.logout(token)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Ignore logout network exceptions, session is cleared locally regardless
            } finally {
                userStore.clear()
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun showFormError(message: String) {
        _uiState.update { it.copy(formError = message) }
    }

    private fun finishSessionRestore() {
        _uiState.update { it.copy(isRestoringSession = false) }
    }

    private val AuthUser.dashboardName: String
        get() = name.takeIf(String::isNotBlank) ?: username

    private fun AuthUser?.dashboardNameOr(fallback: String): String =
        this?.dashboardName?.takeIf(String::isNotBlank) ?: fallback

    private companion object {
        const val MIN_SESSION_CHECK_DISPLAY_MS = 700L
        const val LOG_TAG = "ScannerTrackerApi"
    }
}
