package com.umar.scannertracker.feature.dashboard.presentation

import android.util.Log
import cafe.adriel.voyager.hilt.ScreenModelFactory
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.auth.data.SessionManager
import com.umar.scannertracker.feature.dashboard.data.ScannerCheckoutRepository
import com.umar.scannertracker.feature.dashboard.data.ScannerPhotoRequiredException
import com.umar.scannertracker.feature.auth.data.LoginRepository
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore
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
    val photoRequiredAction: ScannerAction? = null,
    val processingAction: ScannerAction? = null,
    val isRefreshing: Boolean = false,
    val refreshError: String? = null,
    val lookupError: String? = null,
    val actionError: String? = null
)

enum class ScannerAction {
    CheckOut,
    Return
}

sealed interface DashboardEffect {
    data object SessionExpired : DashboardEffect
}

class DashboardScreenModel @AssistedInject constructor(
    @Assisted scannerInfo: ScannerModel?,
    @Assisted("lookupError") initialLookupError: String?,
    private val checkoutRepository: ScannerCheckoutRepository,
    private val loginRepository: LoginRepository,
    private val sessionManager: SessionManager,
    private val scannerStore: ScannerSetupStore,
    @Assisted("androidId") private val androidId: String?
) : ScreenModel {
    @AssistedFactory
    interface Factory : ScreenModelFactory {
        fun create(
            scannerInfo: ScannerModel?,
            @Assisted("lookupError") initialLookupError: String?,
            @Assisted("androidId") androidId: String?
        ): DashboardScreenModel
    }
    private val _uiState = MutableStateFlow(
        DashboardUiState(
            scannerInfo = scannerInfo,
            lookupError = initialLookupError
        )
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<DashboardEffect>(capacity = Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    suspend fun trustedCaptureTimestamp(): String {
        return try {
            checkoutRepository.serverTimestamp()
        } catch (error: SessionExpiredException) {
            effectChannel.send(DashboardEffect.SessionExpired)
            throw error
        }
    }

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
                persistScanner(scanner)
                _uiState.update {
                    it.copy(
                        scannerInfo = scanner,
                        pendingAction = null,
                        isRefreshing = false,
                        lookupError = null
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SessionExpiredException) {
                _uiState.update { it.copy(isRefreshing = false) }
                effectChannel.send(DashboardEffect.SessionExpired)
            } catch (error: Exception) {
                Log.e(
                    LOG_TAG,
                    "Dashboard refresh failed: ${error.javaClass.simpleName}: ${error.message}",
                    error
                )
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

        executeScannerAction(action = action, scannerInfo = scannerInfo, photoBytes = null)
    }

    fun submitPhotoAction(action: ScannerAction, photoBytes: ByteArray) {
        val scannerInfo = _uiState.value.scannerInfo ?: return
        if (_uiState.value.processingAction != null || _uiState.value.isRefreshing) return

        executeScannerAction(action = action, scannerInfo = scannerInfo, photoBytes = photoBytes)
    }

    fun cancelPhotoAction() {
        _uiState.update { it.copy(photoRequiredAction = null) }
    }

    fun onCameraPermissionDenied() {
        _uiState.update {
            it.copy(
                photoRequiredAction = null,
                actionError = "Camera permission is required to take a scanner photo."
            )
        }
    }

    private fun executeScannerAction(
        action: ScannerAction,
        scannerInfo: ScannerModel,
        photoBytes: ByteArray?
    ) {
        _uiState.update {
            it.copy(
                pendingAction = null,
                photoRequiredAction = null,
                processingAction = action,
                actionError = null
            )
        }

        screenModelScope.launch {
            try {
                val updatedScanner = when (action) {
                    ScannerAction.CheckOut -> checkoutRepository.checkOut(scannerInfo, androidId, photoBytes)
                    ScannerAction.Return -> checkoutRepository.returnScanner(scannerInfo, androidId, photoBytes)
                }
                persistScanner(updatedScanner)
                _uiState.update {
                    it.copy(scannerInfo = updatedScanner, processingAction = null)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SessionExpiredException) {
                _uiState.update { it.copy(processingAction = null) }
                effectChannel.send(DashboardEffect.SessionExpired)
            } catch (photoRequired: ScannerPhotoRequiredException) {
                _uiState.update {
                    if (photoBytes == null) {
                        it.copy(
                            processingAction = null,
                            photoRequiredAction = action,
                            actionError = null
                        )
                    } else {
                        it.copy(
                            processingAction = null,
                            actionError = photoRequired.message ?: "A scanner photo is required."
                        )
                    }
                }
            } catch (error: Exception) {
                Log.e(
                    LOG_TAG,
                    "Scanner action $action failed (withPhoto=${photoBytes != null}, " +
                        "photoSizeBytes=${photoBytes?.size ?: 0}): ${error.javaClass.simpleName}: ${error.message}",
                    error
                )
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

    private fun persistScanner(scanner: ScannerModel?) {
        if (scanner == null) scannerStore.clear() else scannerStore.save(scanner)
    }

    private companion object {
        const val LOG_TAG = "ScannerTrackerApi"
    }
}
