package com.umar.scannertracker.feature.scanner_setup.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.feature.auth.presentation.LoginScreen

class ScannerSetupScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var uiState by remember { mutableStateOf(ScannerSetupUiState()) }

        ScannerSetupContent(
            uiState = uiState,
            onAssetTagChange = {
                uiState = uiState.copy(assetTag = it, assetTagError = null, formError = null)
            },
            onNameChange = {
                uiState = uiState.copy(name = it, nameError = null, formError = null)
            },
            onModelChange = {
                uiState = uiState.copy(model = it, modelError = null, formError = null)
            },
            onSerialNumberChange = {
                uiState = uiState.copy(serialNumber = it, serialNumberError = null, formError = null)
            },
            onSaveClick = { payload ->
                // Persist payload & mark setup completed, then navigate to LoginScreen
                navigator.replaceAll(LoginScreen())
            }
        )
    }
}