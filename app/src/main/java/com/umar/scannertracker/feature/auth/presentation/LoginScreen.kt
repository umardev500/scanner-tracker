package com.umar.scannertracker.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.flow.collect
import com.umar.scannertracker.feature.auth.data.ApiLoginRepository
import com.umar.scannertracker.core.device.DeviceInfoProvider
import com.umar.scannertracker.feature.auth.data.SessionManager
import com.umar.scannertracker.feature.auth.data.AuthUserStore
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore

class LoginScreen : Screen {
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val deviceInfo = remember(context) { DeviceInfoProvider.get(context) }
        val screenModel = rememberScreenModel {
            LoginScreenModel(
                loginRepository = ApiLoginRepository(context),
                sessionManager = SessionManager(context),
                userStore = AuthUserStore(context),
                androidId = deviceInfo.androidId,
                onDeviceRegistrationResolved = { scanner ->
                    if (scanner == null) ScannerSetupStore.clear(context)
                    else ScannerSetupStore.save(context, scanner)
                }
            )
        }
        val uiState by screenModel.uiState.collectAsState()

        LaunchedEffect(screenModel, navigator) {
            screenModel.effects.collect { effect ->
                when (effect) {
                    is LoginEffect.OpenDashboard -> navigator.replaceAll(
                        DashboardScreen(
                            username = effect.displayName,
                            initialLookupError = effect.lookupError
                        )
                    )
                }
            }
        }

        if (uiState.isRestoringSession) {
            SessionCheckingContent()
        } else {
            LoginContent(
                uiState = uiState,
                onUsernameChange = screenModel::onUsernameChange,
                onPasswordChange = screenModel::onPasswordChange,
                onSignInClick = screenModel::signIn,
                onForgotPasswordClick = {
                    // Handle forgot password action here
                }
            )
        }
    }
}
