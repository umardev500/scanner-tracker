package com.umar.scannertracker.feature.dashboard.data

import android.net.Uri
import android.util.Log
import com.umar.scannertracker.BuildConfig
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.auth.data.SessionManager
import javax.inject.Inject
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class ScannerPhotoRequiredException(message: String) : IOException(message)

class ScannerCheckoutRepository @Inject constructor(
    private val sessionManager: SessionManager
) {

    suspend fun checkOut(
        scanner: ScannerModel,
        androidId: String?,
        photoBytes: ByteArray? = null
    ): ScannerModel =
        updateScanner(
            scanner = scanner,
            action = "checkout",
            successfulStatus = "checked_out",
            androidId = androidId,
            photoBytes = photoBytes
        )

    suspend fun returnScanner(
        scanner: ScannerModel,
        androidId: String?,
        photoBytes: ByteArray? = null
    ): ScannerModel =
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
                existingAccessToken = accessToken,
                photoBytes = photoBytes
            )
        }

    suspend fun serverTimestamp(): String = withContext(Dispatchers.IO) {
        val accessToken = sessionManager.accessToken()
        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/time"
        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            useCaches = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("Authorization", "Bearer $accessToken")
        }

        try {
            val statusCode = connection.responseCode
            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                throw SessionExpiredException()
            }
            if (statusCode !in 200..299) {
                throw IOException("Unable to get trusted server time (HTTP $statusCode).")
            }

            val responseBody = connection.inputStream
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val utcTimestamp = JSONObject(responseBody).optString("utc")
                .takeIf(String::isNotBlank)
                ?: throw IOException("The server time response did not include a UTC timestamp.")

            try {
                java.time.Instant.parse(utcTimestamp).toString()
            } catch (error: Exception) {
                throw IOException("The server returned an invalid UTC timestamp.", error)
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun updateScanner(
        scanner: ScannerModel,
        action: String,
        successfulStatus: String,
        androidId: String?,
        existingAccessToken: String? = null,
        photoBytes: ByteArray? = null
    ): ScannerModel = withContext(Dispatchers.IO) {
        val accessToken = existingAccessToken ?: sessionManager.accessToken()
        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/scanners/${scanner.id}/$action"
        logDebug("Request: POST $requestUrl (withPhoto=${photoBytes != null}, photoSizeBytes=${photoBytes?.size ?: 0})")
        logDebug("Authorization: Bearer [REDACTED]")

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = if (photoBytes != null) PHOTO_UPLOAD_READ_TIMEOUT_MS else READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $accessToken")
        }

        try {
            if (photoBytes != null) {
                val boundary = "ScannerPhotoBoundary-${UUID.randomUUID()}"
                val header = buildString {
                    append("--").append(boundary).append("\r\n")
                    append("Content-Disposition: form-data; name=\"photo\"; filename=\"scanner-photo.png\"\r\n")
                    append("Content-Type: image/png\r\n")
                    append("\r\n")
                }.toByteArray(Charsets.UTF_8)
                val footer = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)

                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                connection.setFixedLengthStreamingMode(header.size + photoBytes.size + footer.size)
                connection.outputStream.buffered().use { output ->
                    output.write(header)
                    output.write(photoBytes)
                    output.write(footer)
                    output.flush()
                }
            }

            val statusCode = connection.responseCode
            val contentType = connection.contentType
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug(
                "Scanner $action response: HTTP $statusCode, contentType=$contentType, ${responseBody.length} characters"
            )

            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                logError("Scanner $action unauthorized: HTTP $statusCode, body=${responseBody.take(MAX_LOG_BODY_CHARS)}")
                throw SessionExpiredException()
            }
            if (statusCode !in 200..299) {
                logError(
                    "Scanner $action failed: HTTP $statusCode, contentType=$contentType, " +
                        "withPhoto=${photoBytes != null}, photoSizeBytes=${photoBytes?.size ?: 0}, " +
                        "body=${responseBody.take(MAX_LOG_BODY_CHARS)}"
                )
                val message = errorMessage(statusCode, responseBody, contentType)
                if (isPhotoRequiredError(statusCode, message)) {
                    throw ScannerPhotoRequiredException(message)
                }
                throw IOException(message)
            }

            val actionResponseScanner = scannerFromResponse(responseBody, scanner, successfulStatus)
            try {
                findScannerByAndroidId(androidId, accessToken).also {
                    logDebug("Scanner state synchronized after $action")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logError("Scanner sync after $action failed: ${error.javaClass.simpleName}: ${error.message}", error)
                actionResponseScanner
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: SessionExpiredException) {
            throw error
        } catch (error: ScannerPhotoRequiredException) {
            throw error
        } catch (error: Exception) {
            logError(
                "Scanner $action exception (withPhoto=${photoBytes != null}, photoSizeBytes=${photoBytes?.size ?: 0}): " +
                    "${error.javaClass.simpleName}: ${error.message}",
                error
            )
            throw error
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
            val contentType = connection.contentType
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug(
                "Scanner Android ID lookup: HTTP $statusCode, contentType=$contentType, ${responseBody.length} characters"
            )

            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                logError("Scanner Android ID lookup unauthorized: HTTP $statusCode, body=${responseBody.take(MAX_LOG_BODY_CHARS)}")
                throw SessionExpiredException()
            }
            if (statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
                throw IOException("This device is no longer registered with a scanner.")
            }
            if (statusCode !in 200..299) {
                logError(
                    "Scanner Android ID lookup failed: HTTP $statusCode, contentType=$contentType, " +
                        "body=${responseBody.take(MAX_LOG_BODY_CHARS)}"
                )
                throw IOException(errorMessage(statusCode, responseBody, contentType))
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
                (
                    contentType?.contains("text/plain", ignoreCase = true) == true ||
                        (
                            contentType.isNullOrBlank() &&
                                !it.startsWith("<") &&
                                !it.startsWith("{") &&
                                !it.startsWith("[") &&
                                it.length <= MAX_PLAIN_TEXT_MESSAGE_CHARS
                            )
                    )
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
            HttpURLConnection.HTTP_ENTITY_TOO_LARGE -> "The photo is too large to upload. Please try again."
            HttpURLConnection.HTTP_UNSUPPORTED_TYPE -> "Unsupported photo format."
            in 500..599 -> "Server error (HTTP $statusCode). Please try again."
            else -> "Scanner action failed (HTTP $statusCode). Please try again."
        }
    }

    private fun isPhotoRequiredError(statusCode: Int, message: String): Boolean =
        statusCode == HttpURLConnection.HTTP_BAD_REQUEST &&
            message.contains("photo is required", ignoreCase = true)

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, message)
    }

    private fun logError(message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(LOG_TAG, message, throwable)
        } else {
            Log.e(LOG_TAG, message)
        }
    }

    private companion object {
        const val LOG_TAG = "ScannerTrackerApi"
        const val CONNECTION_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
        const val PHOTO_UPLOAD_READ_TIMEOUT_MS = 60_000
        const val MAX_LOG_BODY_CHARS = 1000
        const val MAX_PLAIN_TEXT_MESSAGE_CHARS = 200
    }
}
