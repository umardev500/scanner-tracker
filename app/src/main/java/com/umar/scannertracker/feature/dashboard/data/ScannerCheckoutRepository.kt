package com.umar.scannertracker.feature.dashboard.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.umar.scannertracker.BuildConfig
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.auth.data.SessionManager
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ScannerCheckoutRepository(context: Context) {
    private val sessionManager = SessionManager(context.applicationContext)

    suspend fun checkOut(scanner: ScannerModel, androidId: String?): ScannerModel =
        updateScanner(scanner, "checkout", "checked_out", androidId)

    suspend fun returnScanner(scanner: ScannerModel, androidId: String?): ScannerModel =
        withContext(Dispatchers.IO) {
            val accessToken = sessionManager.accessToken()
            val latestScanner = findScannerByAndroidId(androidId, accessToken)
            if (!latestScanner.isInUse) {
                throw IOException("This scanner is no longer checked out to this device. Refresh the dashboard.")
            }
            updateScanner(
                scanner = latestScanner,
                action = "return",
                successfulStatus = "available",
                androidId = androidId,
                existingAccessToken = accessToken
            )
        }

    private suspend fun updateScanner(
        scanner: ScannerModel,
        action: String,
        successfulStatus: String,
        androidId: String?,
        existingAccessToken: String? = null
    ): ScannerModel = withContext(Dispatchers.IO) {
        val accessToken = existingAccessToken ?: sessionManager.accessToken()
        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/scanners/${scanner.id}/$action"
        logDebug("Request: POST $requestUrl")
        logDebug("Authorization: Bearer [REDACTED]")

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $accessToken")
        }

        try {
            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug("Scanner $action response: HTTP $statusCode, ${responseBody.length} characters")

            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                throw SessionExpiredException()
            }
            if (statusCode !in 200..299) {
                throw IOException(errorMessage(statusCode, responseBody, connection.contentType))
            }

            val actionResponseScanner = scannerFromResponse(responseBody, scanner, successfulStatus)
            try {
                findScannerByAndroidId(androidId, accessToken).also {
                    logDebug("Scanner state synchronized after $action")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logDebug("Scanner sync after $action failed: ${error.javaClass.simpleName}")
                actionResponseScanner
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun findScannerByAndroidId(androidId: String?, accessToken: String): ScannerModel {
        val deviceId = androidId?.takeIf(String::isNotBlank)
            ?: throw IOException("This device's Android ID is unavailable.")
        val encodedAndroidId = Uri.encode(deviceId)
        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/scanners/by-android-id/$encodedAndroidId"
        logDebug("Request: GET ${BuildConfig.API_BASE_URL.trimEnd('/')}/scanners/by-android-id/[REDACTED]")

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $accessToken")
        }

        try {
            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug("Scanner Android ID lookup: HTTP $statusCode, ${responseBody.length} characters")

            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                throw SessionExpiredException()
            }
            if (statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
                throw IOException("This device is no longer registered with a scanner.")
            }
            if (statusCode !in 200..299) {
                throw IOException(errorMessage(statusCode, responseBody, connection.contentType))
            }

            val response = JSONObject(responseBody)
            val scannerJson = response.optJSONObject("scanner")
                ?: response.optJSONObject("data")?.optJSONObject("scanner")
                ?: response.optJSONObject("data")
                ?: response

            return ScannerModel(
                id = scannerJson.getInt("id"),
                assetTag = scannerJson.getString("asset_tag"),
                name = scannerJson.getString("name"),
                model = scannerJson.getString("model"),
                serialNumber = scannerJson.getString("serial_number"),
                status = scannerJson.optString("status", "available")
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun scannerFromResponse(
        responseBody: String,
        currentScanner: ScannerModel,
        fallbackStatus: String
    ): ScannerModel {
        if (responseBody.isBlank()) return currentScanner.copy(status = fallbackStatus)

        val response = JSONObject(responseBody)
        val scannerJson = response.optJSONObject("scanner")
            ?: response.optJSONObject("data")?.optJSONObject("scanner")
            ?: response.optJSONObject("data")
            ?: response

        return currentScanner.copy(
            id = scannerJson.optInt("id", currentScanner.id),
            assetTag = scannerJson.optString("asset_tag", currentScanner.assetTag),
            name = scannerJson.optString("name", currentScanner.name),
            model = scannerJson.optString("model", currentScanner.model),
            serialNumber = scannerJson.optString("serial_number", currentScanner.serialNumber),
            status = scannerJson.optString("status", fallbackStatus)
        )
    }

    private fun errorMessage(
        statusCode: Int,
        responseBody: String,
        contentType: String? = null
    ): String {
        val trimmedBody = responseBody.trim()
        val jsonMessage = runCatching {
            val response = JSONObject(trimmedBody)
            response.optString("message").takeIf(String::isNotBlank)
                ?: response.optString("error").takeIf(String::isNotBlank)
        }.getOrNull()

        val plainTextMessage = trimmedBody.takeIf {
            jsonMessage == null &&
                it.isNotBlank() &&
                contentType?.contains("text/plain", ignoreCase = true) == true
        }

        val serverMessage = jsonMessage ?: plainTextMessage
        if (serverMessage != null) {
            return if (statusCode == HttpURLConnection.HTTP_BAD_REQUEST &&
                serverMessage.contains("photo is required", ignoreCase = true)
            ) {
                serverMessage.replaceFirstChar(Char::uppercase)
                    .let { if (it.endsWith('.')) it else "$it." }
            } else {
                serverMessage
            }
        }

        return when (statusCode) {
            HttpURLConnection.HTTP_BAD_REQUEST -> "Invalid request. Please try again."
            HttpURLConnection.HTTP_UNAUTHORIZED -> "Your session has expired. Please sign in again."
            HttpURLConnection.HTTP_FORBIDDEN -> "You don't have permission to perform this action."
            HttpURLConnection.HTTP_NOT_FOUND -> "This scanner could not be found. Refresh and try again."
            HttpURLConnection.HTTP_CONFLICT -> "This scanner's status has changed. Refresh and try again."
            else -> "Scanner action failed. Please try again."
        }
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
