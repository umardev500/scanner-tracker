package com.umar.scannertracker.feature.scanner_setup.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ScannerModel(
    val id: Int,
    @SerialName("asset_tag")
    val assetTag: String,
    val name: String,
    val model: String,
    @SerialName("serial_number")
    val serialNumber: String,
    val status: String
) {
    val isAvailable: Boolean
        get() = status.trim().equals("available", ignoreCase = true)

    /** The API may label an active checkout as `in_use` or `checked_out`. */
    val isInUse: Boolean
        get() = status.trim().lowercase() in setOf("in_use", "checked_out")
}
