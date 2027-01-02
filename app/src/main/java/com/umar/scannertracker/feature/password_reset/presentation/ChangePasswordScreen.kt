package com.umar.scannertracker.feature.password_reset.presentation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.hilt.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.di.ScreenDependencies
import com.umar.scannertracker.feature.auth.presentation.LoginScreen
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import dagger.hilt.android.EntryPointAccessors

class ChangePasswordScreen(
    private val isFirstLogin: Boolean = false,
    private val username: String = ""
) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val screenModel = getScreenModel<ChangePasswordScreenModel>()
        val uiState by screenModel.uiState.collectAsState()
        var showSessionExpiredDialog by rememberSaveable { mutableStateOf(false) }
        var showSuccessDialog by rememberSaveable { mutableStateOf(false) }

        val dependencies = remember(context) {
            EntryPointAccessors.fromApplication(context.applicationContext, ScreenDependencies::class.java)
        }

        LaunchedEffect(screenModel, navigator) {
            screenModel.effects.collect { effect ->
                when (effect) {
                    ChangePasswordEffect.PasswordChangedSuccessfully -> {
                        showSuccessDialog = true
                    }
                    ChangePasswordEffect.SessionExpired -> {
                        showSessionExpiredDialog = true
                    }
                }
            }
        }

        ChangePasswordContent(
            uiState = uiState,
            isFirstLogin = isFirstLogin,
            onCurrentPasswordChange = screenModel::onCurrentPasswordChange,
            onNewPasswordChange = screenModel::onNewPasswordChange,
            onConfirmPasswordChange = screenModel::onConfirmPasswordChange,
            onSubmit = screenModel::submitPasswordChange,
            onBackClick = { navigator.pop() }
        )

        if (showSuccessDialog) {
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = {
                    showSuccessDialog = false
                    if (isFirstLogin) {
                        navigator.replaceAll(DashboardScreen(username))
                    } else {
                        navigator.pop()
                    }
                },
                title = { Text("Password updated") },
                text = { Text("Your password has been changed successfully.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showSuccessDialog = false
                            if (isFirstLogin) {
                                navigator.replaceAll(DashboardScreen(username))
                            } else {
                                navigator.pop()
                            }
                        }
                    ) {
                        Text("OK")
                    }
                }
            )
        }

        if (showSessionExpiredDialog) {
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = {
                    showSessionExpiredDialog = false
                    dependencies.accessTokenStore().clear()
                    dependencies.authUserStore().clear()
                    dependencies.scannerSetupStore().clear()
                    navigator.replaceAll(LoginScreen())
                },
                title = { Text("Session expired") },
                text = { Text("Your session has expired. Please sign in again.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showSessionExpiredDialog = false
                            dependencies.accessTokenStore().clear()
                            dependencies.authUserStore().clear()
                            dependencies.scannerSetupStore().clear()
                            navigator.replaceAll(LoginScreen())
                        }
                    ) {
                        Text("OK")
                    }
                }
            )
        }
    }
}
