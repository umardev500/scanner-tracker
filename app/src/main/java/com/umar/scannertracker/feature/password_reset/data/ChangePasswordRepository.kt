package com.umar.scannertracker.feature.password_reset.data

import android.util.Log
import com.umar.scannertracker.BuildConfig
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.auth.data.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ChangePasswordResult {
    data object Success : ChangePasswordResult
    data class Error(val message: String) : ChangePasswordResult
    data object SessionExpired : ChangePasswordResult
}

interface ChangePasswordRepository {
    suspend fun changePassword(currentPassword: String, newPassword: String): ChangePasswordResult
}

@Singleton
class ApiChangePasswordRepository @Inject constructor(
    private val sessionManager: SessionManager
) : ChangePasswordRepository {

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String
    ): ChangePasswordResult = withContext(Dispatchers.IO) {
        val accessToken = try {
            sessionManager.accessToken()
        } catch (_: SessionExpiredException) {
            return@withContext ChangePasswordResult.SessionExpired
        }

        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/users/me/password"
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, "Request: PUT $requestUrl")

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Authorization", "Bearer $accessToken")
        }

        try {
            val requestBody = JSONObject()
                .put("current_password", currentPassword)
                .put("new_password", newPassword)
                .toString()

            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(requestBody)
            }

            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (BuildConfig.DEBUG) {
                Log.d(LOG_TAG, "Change password response: HTTP $statusCode, body length=${responseBody.length}")
            }

            when (statusCode) {
                in 200..299 -> ChangePasswordResult.Success
                HttpURLConnection.HTTP_UNAUTHORIZED -> ChangePasswordResult.SessionExpired
                else -> {
                    val errorMessage = parseErrorMessage(statusCode, responseBody)
                    ChangePasswordResult.Error(errorMessage)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (BuildConfig.DEBUG) Log.e(LOG_TAG, "Change password failed", error)
            ChangePasswordResult.Error(error.message ?: "Network error. Please check your connection and try again.")
        } finally {
            connection.disconnect()
        }
    }

    private fun parseErrorMessage(statusCode: Int, responseBody: String): String {
        val jsonMessage = runCatching {
            val response = JSONObject(responseBody.trim())
            response.optString("message").takeIf(String::isNotBlank)
                ?: response.optString("error").takeIf(String::isNotBlank)
                ?: response.optJSONObject("errors")?.let { errors ->
                    errors.keys().asSequence().mapNotNull { key ->
                        val errArr = errors.optJSONArray(key)
                        if (errArr != null && errArr.length() > 0) {
                            errArr.getString(0)
                        } else {
                            errors.optString(key).takeIf(String::isNotBlank)
                        }
                    }.joinToString("\n")
                }
        }.getOrNull()

        return jsonMessage?.takeIf(String::isNotBlank) ?: when (statusCode) {
            HttpURLConnection.HTTP_BAD_REQUEST -> "Invalid request. Please check your current password."
            HttpURLConnection.HTTP_FORBIDDEN -> "You don't have permission to update this password."
            HTTP_UNPROCESSABLE_ENTITY -> "The provided password does not meet requirements."
            in 500..599 -> "Server error. Please try again later."
            else -> "Password update failed. Please try again."
        }
    }

    private companion object {
        const val LOG_TAG = "ScannerTrackerApi"
        const val CONNECTION_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
        const val HTTP_UNPROCESSABLE_ENTITY = 422
    }
}
