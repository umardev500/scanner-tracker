package com.umar.scannertracker.feature.scanner_setup.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import com.umar.scannertracker.core.device.DeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class ScannerSetupScreenModel(
    val deviceInfo: DeviceInfo
) : ScreenModel {
    private val _uiState = MutableStateFlow(ScannerSetupUiState(model = deviceInfo.model))
    val uiState: StateFlow<ScannerSetupUiState> = _uiState.asStateFlow()

    fun onAssetTagChange(value: String) {
        _uiState.update { it.copy(assetTag = value, assetTagError = null, formError = null) }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, nameError = null, formError = null) }
    }

    fun onModelChange(value: String) {
        _uiState.update { it.copy(model = value, modelError = null, formError = null) }
    }

    fun onSerialNumberChange(value: String) {
        _uiState.update { it.copy(serialNumber = value, serialNumberError = null, formError = null) }
    }
}
