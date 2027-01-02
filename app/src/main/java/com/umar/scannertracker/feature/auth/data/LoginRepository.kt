package com.umar.scannertracker.feature.auth.data

import android.net.Uri
import android.util.Log
import com.umar.scannertracker.BuildConfig
import com.umar.scannertracker.core.security.AccessTokenStore
import javax.inject.Inject
import com.umar.scannertracker.feature.auth.model.AuthRole
import com.umar.scannertracker.feature.auth.model.AuthUser
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class TokenResponse(
    val mustChangePassword: Boolean = false,
    val accessToken: String,
    val refreshToken: String = "",
    val sessionId: String = "",
    val tokenType: String,
    val expiresAt: String
)

sealed interface LoginResult {
    data class DeviceRegistered(
        val scanner: ScannerModel,
        val user: AuthUser?,
        val mustChangePassword: Boolean = false
    ) : LoginResult

    data class DeviceNotRegistered(
        val user: AuthUser?,
        val mustChangePassword: Boolean = false
    ) : LoginResult

    data class DeviceLookupFailed(
        val user: AuthUser?,
        val message: String,
        val mustChangePassword: Boolean = false
    ) : LoginResult

    data object InvalidCredentials : LoginResult
    data object ServiceUnavailable : LoginResult
}

fun interface LoginRepository {
    suspend fun signIn(username: String, password: String, androidId: String?): LoginResult

    suspend fun findRegisteredScanner(androidId: String?, accessToken: String): ScannerModel? = null

    suspend fun getCurrentUser(accessToken: String): AuthUser? = null

    suspend fun logout(accessToken: String? = null): Boolean = true
}

class ApiLoginRepository @Inject constructor(
    private val tokenStore: AccessTokenStore,
    private val userStore: AuthUserStore
) : LoginRepository {

    override suspend fun signIn(
        username: String,
        password: String,
        androidId: String?
    ): LoginResult = withContext(Dispatchers.IO) {
        val session = try {
            login(username.trim(), password)
        } catch (error: LoginApiException) {
            logDebug("Login response: HTTP ${error.statusCode}")
            return@withContext if (error.statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                LoginResult.InvalidCredentials
            } else {
                LoginResult.ServiceUnavailable
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logDebug("Login request failed: ${error.javaClass.simpleName}")
            return@withContext LoginResult.ServiceUnavailable
        }

        runCatching {
            tokenStore.save(
                token = session.accessToken,
                refreshToken = session.refreshToken,
                sessionId = session.sessionId,
                tokenType = session.tokenType,
                username = username.trim(),
                expiresAt = session.expiresAt
            )
        }
            .onFailure { logDebug("Access token storage failed: ${it.javaClass.simpleName}") }

        userStore.clear()
        val user = try {
            fetchCurrentUser(session).also { userStore.save(it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logDebug("Profile fetch failed after successful login: ${error.javaClass.simpleName}")
            null
        }

        val scannerResult = try {
            val scanner = androidId?.takeIf(String::isNotBlank)?.let { findScanner(it, session) }
            if (scanner == null) {
                LoginResult.DeviceNotRegistered(user, session.mustChangePassword)
            } else {
                LoginResult.DeviceRegistered(scanner, user, session.mustChangePassword)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e(
                LOG_TAG,
                "Scanner lookup failed after successful login: ${error.javaClass.simpleName}: ${error.message}",
                error
            )
            LoginResult.DeviceLookupFailed(
                user = user,
                message = error.message ?: "Couldn't verify this device. Please try again.",
                mustChangePassword = session.mustChangePassword
            )
        }

        scannerResult
    }

    override suspend fun findRegisteredScanner(androidId: String?, accessToken: String): ScannerModel? =
        withContext(Dispatchers.IO) {
            val deviceId = androidId?.takeIf(String::isNotBlank) ?: return@withContext null
            findScanner(
                androidId = deviceId,
                session = TokenResponse(
                    accessToken = accessToken,
                    tokenType = "Bearer",
                    expiresAt = ""
                )
            )
        }

    override suspend fun getCurrentUser(accessToken: String): AuthUser =
        withContext(Dispatchers.IO) {
            fetchCurrentUser(
                TokenResponse(
                    accessToken = accessToken,
                    tokenType = "Bearer",
                    expiresAt = ""
                )
            ).also { userStore.save(it) }
        }

    override suspend fun logout(accessToken: String?): Boolean = withContext(Dispatchers.IO) {
        val token = accessToken ?: tokenStore.get()
        if (token.isNullOrBlank()) {
            tokenStore.clear()
            userStore.clear()
            return@withContext true
        }

        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/auth/logout"
        logDebug("Request: POST $requestUrl")
        logDebug("Authorization: Bearer [REDACTED]")

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
        }

        try {
            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug("Logout response: HTTP $statusCode, ${responseBody.length} characters")

            statusCode == HttpURLConnection.HTTP_NO_CONTENT || statusCode in 200..299
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logDebug("Logout request failed: ${error.javaClass.simpleName}")
            false
        } finally {
            tokenStore.clear()
            userStore.clear()
            connection.disconnect()
        }
    }

    private fun login(username: String, password: String): TokenResponse {
        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/auth/login"
        logDebug("Request: POST $requestUrl")
        logDebug("Request body: {username: [REDACTED], password: [REDACTED]}")

        val connection = (URL(requestUrl)
            .openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }

        return try {
            val requestBody = JSONObject()
                .put("username", username)
                .put("password", password)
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
            logDebug("Login response: HTTP $statusCode, ${responseBody.length} characters")

            if (statusCode !in 200..299) {
                throw LoginApiException(statusCode)
            }

            val response = JSONObject(responseBody)
            TokenResponse(
                mustChangePassword = response.optBoolean("must_change_password", false),
                accessToken = response.getString("access_token"),
                refreshToken = response.getString("refresh_token"),
                sessionId = response.getString("session_id"),
                tokenType = response.optString("token_type", "Bearer"),
                expiresAt = response.optString("expires_at")
            ).also { session ->
                if (session.accessToken.isBlank()) {
                    throw IOException("Login response did not contain an access token")
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun findScanner(androidId: String, session: TokenResponse): ScannerModel? {
        val encodedAndroidId = Uri.encode(androidId)
        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/scanners/by-android-id/$encodedAndroidId"
        logDebug("Request: GET ${BuildConfig.API_BASE_URL.trimEnd('/')}/scanners/by-android-id/[REDACTED]")
        logDebug("Authorization: ${session.tokenType} [REDACTED]")

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "${session.tokenType} ${session.accessToken}")
        }

        return try {
            val statusCode = connection.responseCode
            val contentType = connection.contentType
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug("Scanner lookup response: HTTP $statusCode, contentType=$contentType, ${responseBody.length} characters")

            if (statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
                Log.w(LOG_TAG, "Scanner lookup returned HTTP 404 (device not registered)")
                return null
            }
            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                Log.e(LOG_TAG, "Scanner lookup unauthorized: HTTP $statusCode, body=${responseBody.take(MAX_LOG_BODY_CHARS)}")
                throw SessionExpiredException()
            }
            if (statusCode !in 200..299) {
                val message = lookupErrorMessage(statusCode, responseBody, contentType)
                Log.e(
                    LOG_TAG,
                    "Scanner lookup failed: HTTP $statusCode, contentType=$contentType, " +
                        "body=${responseBody.take(MAX_LOG_BODY_CHARS)}"
                )
                throw ScannerLookupException(statusCode, message)
            }

            val response = JSONObject(responseBody)
            val scannerJson = response.optJSONObject("scanner")
                ?: response.optJSONObject("data")?.optJSONObject("scanner")
                ?: response.optJSONObject("data")
                ?: response

            ScannerModel(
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

    private fun fetchCurrentUser(session: TokenResponse): AuthUser {
        val requestUrl = "${BuildConfig.API_BASE_URL.trimEnd('/')}/auth/me"
        logDebug("Request: GET $requestUrl")
        logDebug("Authorization: ${session.tokenType} [REDACTED]")

        val connection = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECTION_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "${session.tokenType} ${session.accessToken}")
        }

        return try {
            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseBody = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            logDebug("Current user response: HTTP $statusCode, ${responseBody.length} characters")
            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                Log.e(LOG_TAG, "Current user unauthorized: HTTP $statusCode, body=${responseBody.take(MAX_LOG_BODY_CHARS)}")
                throw SessionExpiredException()
            }
            if (statusCode !in 200..299) {
                Log.e(
                    LOG_TAG,
                    "Current user request failed: HTTP $statusCode, body=${responseBody.take(MAX_LOG_BODY_CHARS)}"
                )
                throw IOException("Couldn't load profile (HTTP $statusCode).")
            }

            val response = JSONObject(responseBody)
            val userJson = response.getJSONObject("user")
            val rolesJson = response.optJSONArray("roles") ?: JSONArray()
            val roles = List(rolesJson.length()) { index ->
                rolesJson.getJSONObject(index).let { roleJson ->
                    AuthRole(id = roleJson.optInt("id"), name = roleJson.optString("name"))
                }
            }
            val permissionsJson = response.optJSONArray("permissions") ?: JSONArray()
            val permissions = List(permissionsJson.length()) { index -> permissionsJson.getString(index) }

            AuthUser(
                id = userJson.getInt("id"),
                name = userJson.optNonNullString("name"),
                username = userJson.optNonNullString("username"),
                email = userJson.optNonNullString("email"),
                bio = userJson.optNonNullString("bio"),
                phone = userJson.optNonNullString("phone"),
                jobTitle = userJson.optNonNullString("job_title"),
                roles = roles,
                permissions = permissions
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.optNonNullString(key: String): String =
        if (isNull(key)) "" else optString(key, "")

    private fun lookupErrorMessage(
        statusCode: Int,
        responseBody: String,
        contentType: String?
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

        return jsonMessage ?: plainTextMessage ?: when (statusCode) {
            HttpURLConnection.HTTP_FORBIDDEN -> "You don't have permission to access this device's scanner (HTTP 403)."
            HttpURLConnection.HTTP_UNAUTHORIZED -> "Your session has expired. Please sign in again."
            in 500..599 -> "Server error while checking device registration (HTTP $statusCode)."
            else -> "Couldn't verify this device (HTTP $statusCode). Please try again."
        }
    }

    private class LoginApiException(val statusCode: Int) : IOException()
    private class ScannerLookupException(val statusCode: Int, message: String) : IOException(message)

    private fun logDebug(message: String) {
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, message)
    }

    private companion object {
        const val LOG_TAG = "ScannerTrackerApi"
        const val CONNECTION_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 15_000
        const val MAX_LOG_BODY_CHARS = 1000
    }
}
