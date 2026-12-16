package com.umar.scannertracker.feature.dashboard.presentation

import androidx.compose.runtime.Composable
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
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore

class DashboardScreen(private val username: String = "") : Screen {
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val screenModel = rememberScreenModel {
            DashboardScreenModel(
                scannerInfo = ScannerSetupStore.get(context)
                    ?: DashboardScreenModel.dummyScannerInfo
            )
        }
        val uiState by screenModel.uiState.collectAsState()

        DashboardContent(
            username = username,
            scannerInfo = uiState.scannerInfo,
            processingAction = uiState.processingAction,
            onCheckoutClick = screenModel::requestCheckout,
            onReturnClick = screenModel::requestReturn
        )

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
                            "Check out ${uiState.scannerInfo.name}?"
                        } else {
                            "Confirm that you have returned ${uiState.scannerInfo.name}."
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
}
