package com.umar.scannertracker.feature.scanner_setup.data

import android.content.Context
import android.util.Log
import com.umar.scannertracker.BuildConfig
import com.umar.scannertracker.core.device.DeviceInfo
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.auth.data.SessionManager
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import com.umar.scannertracker.feature.scanner_setup.model.ScannerSetupPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ScannerRegistrationRepository(context: Context) {
    private val sessionManager = SessionManager(context.applicationContext)

    suspend fun register(payload: ScannerSetupPayload, deviceInfo: DeviceInfo): ScannerModel =
        withContext(Dispatchers.IO) {
            val accessToken = sessionManager.accessToken()
            val androidId = deviceInfo.androidId?.takeIf(String::isNotBlank)
                ?: throw IOException("This device's Android ID is unavailable.")
            val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/scanners"
            logDebug("Request: POST $requestUrl")
            logDebug("Authorization: Bearer [REDACTED]")

            val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECTION_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $accessToken")
            }

            try {
                val requestBody = JSONObject()
                    .put("asset_tag", payload.assetTag)
                    .put("name", payload.name)
                    .put("model", payload.model)
                    .put("serial_number", payload.serialNumber)
                    .put("android_id", androidId)
                    .put("manufacturer", deviceInfo.manufacturer)
                    .put("brand", deviceInfo.brand)
                    .put("device", deviceInfo.device)
                    .put("product", deviceInfo.product)
                    .put("android_version", deviceInfo.androidVersion)
                    .put("sdk_int", deviceInfo.sdkInt)
                    .toString()

                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(requestBody)
                }

                val statusCode = connection.responseCode
                val responseStream = if (statusCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }
                val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                logDebug("Scanner registration response: HTTP $statusCode, ${responseBody.length} characters")

                if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                    throw SessionExpiredException()
                }

                if (statusCode !in 200..299) {
                    throw IOException(
                        when (statusCode) {
                            HttpURLConnection.HTTP_FORBIDDEN -> "You don't have permission to register scanners."
                            HttpURLConnection.HTTP_CONFLICT -> "A scanner with these details is already registered."
                            else -> "Scanner registration failed. Please try again."
                        }
                    )
                }

                parseScanner(responseBody, payload)
            } finally {
                connection.disconnect()
            }
        }

    private fun parseScanner(responseBody: String, request: ScannerSetupPayload): ScannerModel {
        val response = JSONObject(responseBody)
        val scannerJson = response.optJSONObject("scanner")
            ?: response.optJSONObject("data")?.optJSONObject("scanner")
            ?: response.optJSONObject("data")
            ?: response

        return ScannerModel(
            id = scannerJson.optInt("id"),
            assetTag = scannerJson.optString("asset_tag", request.assetTag),
            name = scannerJson.optString("name", request.name),
            model = scannerJson.optString("model", request.model),
            serialNumber = scannerJson.optString("serial_number", request.serialNumber),
            status = scannerJson.optString("status", "available")
        )
    }

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, message)
    }

    private companion object {
        const val LOG_TAG = "ScannerTrackerApi"
        const val CONNECTION_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
    }
}
