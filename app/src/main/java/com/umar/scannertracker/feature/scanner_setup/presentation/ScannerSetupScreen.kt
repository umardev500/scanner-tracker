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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.device.DeviceInfoProvider
import com.umar.scannertracker.core.security.AccessTokenStore
import com.umar.scannertracker.feature.auth.data.AuthUserStore
import com.umar.scannertracker.feature.auth.presentation.LoginScreen
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore
import com.umar.scannertracker.feature.scanner_setup.data.ScannerRegistrationRepository
import kotlinx.coroutines.flow.collect

class ScannerSetupScreen(private val username: String = "") : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        var showSessionExpiredDialog by rememberSaveable { mutableStateOf(false) }
        val screenModel = rememberScreenModel {
            ScannerSetupScreenModel(
                deviceInfo = DeviceInfoProvider.get(context),
                registrationRepository = ScannerRegistrationRepository(context)
            )
        }
        val uiState by screenModel.uiState.collectAsState()

        LaunchedEffect(screenModel, navigator) {
            screenModel.effects.collect { effect ->
                when (effect) {
                    is ScannerSetupEffect.RegistrationCompleted -> {
                        ScannerSetupStore.save(context, effect.scanner)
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
                    AccessTokenStore(context).clear()
                    AuthUserStore(context).clear()
                    ScannerSetupStore.clear(context)
                    navigator.replaceAll(LoginScreen())
                },
                title = { Text("Session expired") },
                text = { Text("Your session has expired. Please sign in again.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showSessionExpiredDialog = false
                            AccessTokenStore(context).clear()
                            AuthUserStore(context).clear()
                            ScannerSetupStore.clear(context)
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
