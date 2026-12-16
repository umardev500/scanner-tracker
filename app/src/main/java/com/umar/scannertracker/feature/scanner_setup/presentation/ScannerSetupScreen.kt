package com.umar.scannertracker.feature.scanner_setup.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.device.DeviceInfoProvider
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel

class ScannerSetupScreen(private val username: String = "") : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val screenModel = rememberScreenModel {
            ScannerSetupScreenModel(DeviceInfoProvider.get(context))
        }
        val uiState by screenModel.uiState.collectAsState()

        ScannerSetupContent(
            deviceInfo = screenModel.deviceInfo,
            uiState = uiState,
            onAssetTagChange = screenModel::onAssetTagChange,
            onNameChange = screenModel::onNameChange,
            onModelChange = screenModel::onModelChange,
            onSerialNumberChange = screenModel::onSerialNumberChange,
            onSaveClick = { payload, _ ->
                ScannerSetupStore.save(
                    context,
                    ScannerModel(
                        id = 4,
                        assetTag = payload.assetTag,
                        name = payload.name,
                        model = payload.model,
                        serialNumber = payload.serialNumber,
                        status = "available"
                    )
                )
                navigator.replaceAll(DashboardScreen(username))
            }
        )
    }
}
