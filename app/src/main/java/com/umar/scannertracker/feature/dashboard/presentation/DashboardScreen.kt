package com.umar.scannertracker.feature.dashboard.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.security.AccessTokenStore
import com.umar.scannertracker.feature.auth.data.AuthUserStore
import com.umar.scannertracker.feature.auth.presentation.LoginScreen
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore
import com.umar.scannertracker.feature.scanner_setup.presentation.ScannerSetupScreen

class DashboardScreen(private val username: String = "") : Screen {
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val authUser = AuthUserStore(context).get()
        val screenModel = rememberScreenModel {
            DashboardScreenModel(
                scannerInfo = ScannerSetupStore.get(context)
            )
        }
        val uiState by screenModel.uiState.collectAsState()

        LaunchedEffect(screenModel) {
            screenModel.refreshScannerInfo(ScannerSetupStore.get(context))
        }

        val scannerInfo = uiState.scannerInfo
        if (scannerInfo == null) {
            UnregisteredDeviceContent(
                username = username,
                canSetUpDevice = authUser?.permissions?.contains(SETUP_SCANNER_PERMISSION) == true,
                onSetUpDeviceClick = { navigator.push(ScannerSetupScreen(username)) },
                onLogoutClick = {
                    AccessTokenStore(context).clear()
                    AuthUserStore(context).clear()
                    ScannerSetupStore.clear(context)
                    navigator.replaceAll(LoginScreen())
                }
            )
        } else {
            DashboardContent(
                username = username,
                scannerInfo = scannerInfo,
                processingAction = uiState.processingAction,
                onCheckoutClick = screenModel::requestCheckout,
                onReturnClick = screenModel::requestReturn
            )
        }

        uiState.pendingAction?.let { action ->
            val isCheckout = action == ScannerAction.CheckOut
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = screenModel::dismissAction,
                title = {
                    Text(if (isCheckout) "Confirm checkout" else "Confirm return")
                },
                text = {
                    Text(
                        if (isCheckout) {
                            "Check out ${scannerInfo?.name.orEmpty()}?"
                        } else {
                            "Confirm that you have returned ${scannerInfo?.name.orEmpty()}."
                        }
                    )
                },
                confirmButton = {
                    TextButton(onClick = screenModel::confirmAction) {
                        Text(if (isCheckout) "Check out" else "Return scanner")
                    }
                },
                dismissButton = {
                    TextButton(onClick = screenModel::dismissAction) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    private companion object {
        const val SETUP_SCANNER_PERMISSION = "scanners.create"
    }
}
