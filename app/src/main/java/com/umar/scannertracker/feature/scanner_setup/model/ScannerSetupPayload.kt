package com.umar.scannertracker.feature.scanner_setup.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ScannerSetupPayload(
    @SerialName("asset_tag")
    val assetTag: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("model")
    val model: String = "",
    @SerialName("serial_number")
    val serialNumber: String = ""
)