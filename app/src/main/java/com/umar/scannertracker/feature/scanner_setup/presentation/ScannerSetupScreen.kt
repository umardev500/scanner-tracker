package com.umar.scannertracker.feature.scanner_setup.presentation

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
import cafe.adriel.voyager.hilt.getScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.di.ScreenDependencies
import dagger.hilt.android.EntryPointAccessors
import com.umar.scannertracker.feature.auth.data.AuthUserStore
import com.umar.scannertracker.feature.auth.presentation.LoginScreen
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import kotlinx.coroutines.flow.collect

class ScannerSetupScreen(private val username: String = "") : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        var showSessionExpiredDialog by rememberSaveable { mutableStateOf(false) }
        val dependencies = remember(context) {
            EntryPointAccessors.fromApplication(context.applicationContext, ScreenDependencies::class.java)
        }
        val scannerStore = dependencies.scannerSetupStore()
        val screenModel = getScreenModel<ScannerSetupScreenModel>()
        val uiState by screenModel.uiState.collectAsState()

        LaunchedEffect(screenModel, navigator) {
            screenModel.effects.collect { effect ->
                when (effect) {
                    is ScannerSetupEffect.RegistrationCompleted -> {
                        scannerStore.save(effect.scanner)
                        navigator.replaceAll(DashboardScreen(username))
                    }
                    ScannerSetupEffect.SessionExpired -> {
                        showSessionExpiredDialog = true
                    }
                }
            }
        }

        ScannerSetupContent(
            deviceInfo = screenModel.deviceInfo,
            uiState = uiState,
            onAssetTagChange = screenModel::onAssetTagChange,
            onNameChange = screenModel::onNameChange,
            onSerialNumberChange = screenModel::onSerialNumberChange,
            onSaveClick = screenModel::registerScanner
        )

        if (showSessionExpiredDialog) {
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = {
                    showSessionExpiredDialog = false
                    dependencies.accessTokenStore().clear()
                    dependencies.authUserStore().clear()
                    scannerStore.clear()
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
                            scannerStore.clear()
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
