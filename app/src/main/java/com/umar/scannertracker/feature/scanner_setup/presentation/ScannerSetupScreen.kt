package com.umar.scannertracker.feature.scanner_setup.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.umar.scannertracker.feature.scanner_setup.data.ScannerRegistrationRepository
import kotlinx.coroutines.flow.collect

class ScannerSetupScreen(private val username: String = "") : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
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
    }
}
