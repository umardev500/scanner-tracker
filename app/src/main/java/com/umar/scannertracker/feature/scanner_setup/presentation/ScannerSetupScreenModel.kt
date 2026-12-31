package com.umar.scannertracker.feature.scanner_setup.presentation

import cafe.adriel.voyager.core.model.ScreenModel
import javax.inject.Inject
import cafe.adriel.voyager.core.model.screenModelScope
import com.umar.scannertracker.core.device.DeviceInfo
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.scanner_setup.data.ScannerRegistrationRepository
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import com.umar.scannertracker.feature.scanner_setup.model.ScannerSetupPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ScannerSetupEffect {
    data class RegistrationCompleted(val scanner: ScannerModel) : ScannerSetupEffect
    data object SessionExpired : ScannerSetupEffect
}

class ScannerSetupScreenModel @Inject constructor(
    val deviceInfo: DeviceInfo,
    private val registrationRepository: ScannerRegistrationRepository
) : ScreenModel {
    private val _uiState = MutableStateFlow(ScannerSetupUiState(model = deviceInfo.model))
    val uiState: StateFlow<ScannerSetupUiState> = _uiState.asStateFlow()

    private val effectChannel = Channel<ScannerSetupEffect>(capacity = Channel.BUFFERED)
    val effects = effectChannel.receiveAsFlow()

    fun onAssetTagChange(value: String) {
        _uiState.update { it.copy(assetTag = value, assetTagError = null, formError = null) }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, nameError = null, formError = null) }
    }

    fun onSerialNumberChange(value: String) {
        _uiState.update { it.copy(serialNumber = value, serialNumberError = null, formError = null) }
    }

    fun registerScanner(payload: ScannerSetupPayload) {
        if (!_uiState.value.canSubmit) return

        screenModelScope.launch {
            _uiState.update { it.copy(isSaving = true, formError = null) }
            try {
                val scanner = registrationRepository.register(payload, deviceInfo)
                effectChannel.send(ScannerSetupEffect.RegistrationCompleted(scanner))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SessionExpiredException) {
                effectChannel.send(ScannerSetupEffect.SessionExpired)
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        formError = error.message ?: "Scanner registration failed. Please try again."
                    )
                }
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }
}
