package com.umar.scannertracker.feature.dashboard.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class DashboardUiState(
    val scannerInfo: ScannerModel?,
    val pendingAction: ScannerAction? = null,
    val processingAction: ScannerAction? = null
)

enum class ScannerAction {
    CheckOut,
    Return
}

class DashboardScreenModel(
    scannerInfo: ScannerModel?
) : ScreenModel {
    private val _uiState = MutableStateFlow(DashboardUiState(scannerInfo))
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    fun refreshScannerInfo(scannerInfo: ScannerModel?) {
        _uiState.update { state ->
            state.copy(
                scannerInfo = scannerInfo,
                pendingAction = if (scannerInfo == null) null else state.pendingAction
            )
        }
    }

    fun requestCheckout() {
        _uiState.update { state ->
            if (state.scannerInfo?.status?.equals("available", ignoreCase = true) == true) {
                state.copy(pendingAction = ScannerAction.CheckOut)
            } else {
                state
            }
        }
    }

    fun requestReturn() {
        _uiState.update { state ->
            if (state.scannerInfo?.status?.equals("checked_out", ignoreCase = true) == true) {
                state.copy(pendingAction = ScannerAction.Return)
            } else {
                state
            }
        }
    }

    fun confirmAction() {
        val action = _uiState.value.pendingAction ?: return
        val scannerInfo = _uiState.value.scannerInfo ?: return
        if (_uiState.value.processingAction != null) return

        _uiState.update {
            it.copy(pendingAction = null, processingAction = action)
        }

        screenModelScope.launch {
            delay(900L)
            _uiState.update { state ->
                val updatedScanner = when (action) {
                    ScannerAction.CheckOut -> scannerInfo.copy(status = "checked_out")
                    ScannerAction.Return -> scannerInfo.copy(status = "available")
                }
                state.copy(scannerInfo = updatedScanner, processingAction = null)
            }
        }
    }

    fun dismissAction() {
        _uiState.update { it.copy(pendingAction = null) }
    }
}
