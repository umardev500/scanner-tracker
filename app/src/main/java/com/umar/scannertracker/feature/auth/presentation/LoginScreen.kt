package com.umar.scannertracker.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.hilt.getScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.flow.collect
import com.umar.scannertracker.core.di.ScreenDependencies
import dagger.hilt.android.EntryPointAccessors
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import com.umar.scannertracker.feature.password_reset.presentation.ChangePasswordScreen

class LoginScreen : Screen {
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val dependencies = remember(context) {
            EntryPointAccessors.fromApplication(context.applicationContext, ScreenDependencies::class.java)
        }
        val screenModel = getScreenModel<LoginScreenModel, LoginScreenModel.Factory> { factory ->
            factory.create(dependencies.deviceInfo().androidId)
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
                    is LoginEffect.OpenMustChangePassword -> navigator.replaceAll(
                        ChangePasswordScreen(
                            isFirstLogin = true,
                            username = effect.displayName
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
