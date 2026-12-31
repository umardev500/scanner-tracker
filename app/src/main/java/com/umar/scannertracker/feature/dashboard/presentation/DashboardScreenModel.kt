package com.umar.scannertracker.feature.dashboard.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.auth.data.SessionManager
import com.umar.scannertracker.feature.dashboard.data.ScannerCheckoutRepository
import com.umar.scannertracker.feature.auth.data.LoginRepository
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val scannerInfo: ScannerModel?,
    val pendingAction: ScannerAction? = null,
    val processingAction: ScannerAction? = null,
    val isRefreshing: Boolean = false,
    val refreshError: String? = null,
    val actionError: String? = null
)

enum class ScannerAction {
    CheckOut,
    Return
}

sealed interface DashboardEffect {
    data object SessionExpired : DashboardEffect
}

class DashboardScreenModel(
    scannerInfo: ScannerModel?,
    private val checkoutRepository: ScannerCheckoutRepository,
    private val loginRepository: LoginRepository,
    private val sessionManager: SessionManager,
    private val androidId: String?,
    private val onScannerUpdated: (ScannerModel?) -> Unit
) : ScreenModel {
    private val _uiState = MutableStateFlow(DashboardUiState(scannerInfo))
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<DashboardEffect>(capacity = Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    fun refreshScannerInfo(scannerInfo: ScannerModel?) {
        _uiState.update { state ->
            state.copy(
                scannerInfo = scannerInfo,
                pendingAction = if (scannerInfo == null) null else state.pendingAction
            )
        }
    }

    fun refresh() {
        if (_uiState.value.isRefreshing || _uiState.value.processingAction != null) return

        screenModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, refreshError = null) }
            try {
                val accessToken = sessionManager.accessToken()
                val scanner = loginRepository.findRegisteredScanner(androidId, accessToken)
                onScannerUpdated(scanner)
                _uiState.update {
                    it.copy(
                        scannerInfo = scanner,
                        pendingAction = null,
                        isRefreshing = false
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SessionExpiredException) {
                _uiState.update { it.copy(isRefreshing = false) }
                effectChannel.send(DashboardEffect.SessionExpired)
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isRefreshing = false,
                        refreshError = error.message ?: "Couldn't refresh dashboard. Try again."
                    )
                }
            }
        }
    }

    fun requestCheckout() {
        _uiState.update { state ->
            if (!state.isRefreshing && state.processingAction == null && state.scannerInfo?.isAvailable == true) {
                state.copy(pendingAction = ScannerAction.CheckOut, actionError = null)
            } else {
                state
            }
        }
    }

    fun requestReturn() {
        _uiState.update { state ->
            if (!state.isRefreshing && state.processingAction == null && state.scannerInfo?.isInUse == true) {
                state.copy(pendingAction = ScannerAction.Return, actionError = null)
            } else {
                state
            }
        }
    }

    fun confirmAction() {
        val action = _uiState.value.pendingAction ?: return
        val scannerInfo = _uiState.value.scannerInfo ?: return
        if (_uiState.value.processingAction != null || _uiState.value.isRefreshing) return

        _uiState.update {
            it.copy(pendingAction = null, processingAction = action, actionError = null)
        }

        screenModelScope.launch {
            try {
                val updatedScanner = when (action) {
                    ScannerAction.CheckOut -> checkoutRepository.checkOut(scannerInfo, androidId)
                    ScannerAction.Return -> checkoutRepository.returnScanner(scannerInfo, androidId)
                }
                onScannerUpdated(updatedScanner)
                _uiState.update {
                    it.copy(scannerInfo = updatedScanner, processingAction = null)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SessionExpiredException) {
                _uiState.update { it.copy(processingAction = null) }
                effectChannel.send(DashboardEffect.SessionExpired)
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        processingAction = null,
                        actionError = error.message ?: "Scanner action failed. Please try again."
                    )
                }
            }
        }
    }

    fun dismissAction() {
        _uiState.update { it.copy(pendingAction = null) }
    }
}
