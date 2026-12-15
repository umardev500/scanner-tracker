package com.umar.scannertracker.feature.scanner_setup.presentation

import com.umar.scannertracker.feature.scanner_setup.model.ScannerSetupPayload

data class ScannerSetupUiState(
    val assetTag: String = "",
    val name: String = "",
    val model: String = "",
    val serialNumber: String = "",
    val assetTagError: String? = null,
    val nameError: String? = null,
    val modelError: String? = null,
    val serialNumberError: String? = null,
    val formError: String? = null,
    val isSaving: Boolean = false
) {
    val canSubmit: Boolean
        get() = assetTag.isNotBlank() &&
                name.isNotBlank() &&
                model.isNotBlank() &&
                serialNumber.isNotBlank() &&
                !isSaving

    fun toPayload(): ScannerSetupPayload = ScannerSetupPayload(
        assetTag = assetTag.trim(),
        name = name.trim(),
        model = model.trim(),
        serialNumber = serialNumber.trim()
    )
}