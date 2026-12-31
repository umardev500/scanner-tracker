package com.umar.scannertracker.feature.auth.data

import android.util.Log
import com.umar.scannertracker.BuildConfig
import com.umar.scannertracker.core.security.AccessTokenStore
import javax.inject.Inject
import javax.inject.Singleton
import com.umar.scannertracker.core.security.StoredSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/** Renews the saved session before its access token expires. */
@Singleton
class SessionManager @Inject constructor(private val store: AccessTokenStore) {

    suspend fun currentSession(): StoredSession? = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            val session = store.getSession() ?: return@withLock null
            val expiresAt = runCatching { Instant.parse(session.expiresAt) }.getOrNull()
            if (expiresAt != null && expiresAt.isAfter(Instant.now().plusSeconds(REFRESH_LEEWAY_SECONDS))) {
                return@withLock session
            }
            if (session.refreshToken.isBlank()) {
                store.clear()
                return@withLock null
            }

            val refreshed = refresh(session.refreshToken) ?: run {
                store.clear()
                return@withLock null
            }
            store.save(
                token = refreshed.accessToken,
                refreshToken = refreshed.refreshToken,
                sessionId = refreshed.sessionId,
                tokenType = refreshed.tokenType,
                username = session.username,
                expiresAt = refreshed.expiresAt
            )
            StoredSession(
                accessToken = refreshed.accessToken,
                refreshToken = refreshed.refreshToken,
                sessionId = refreshed.sessionId,
                tokenType = refreshed.tokenType,
                username = session.username,
                expiresAt = refreshed.expiresAt
            )
        }
    }

    suspend fun accessToken(): String = currentSession()?.accessToken
        ?: throw SessionExpiredException()

    private fun refresh(refreshToken: String): TokenResponse? {
        val url = "${BuildConfig.API_BASE_URL.trimEnd('/')}/auth/refresh"
        if (BuildConfig.DEBUG) Log.d(LOG_TAG, "Request: POST $url")
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        return try {
            val body = JSONObject().put("refresh_token", refreshToken).toString()
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
            val status = connection.responseCode
            if (BuildConfig.DEBUG) Log.d(LOG_TAG, "Refresh response: HTTP $status")
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED || status == HttpURLConnection.HTTP_FORBIDDEN ||
                status == HttpURLConnection.HTTP_BAD_REQUEST
            ) return null
            if (status !in 200..299) throw IOException("Session refresh failed. Please try again.")
            val json = connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
            TokenResponse(
                accessToken = json.getString("access_token"),
                refreshToken = json.getString("refresh_token"),
                sessionId = json.getString("session_id"),
                tokenType = json.getString("token_type"),
                expiresAt = json.getString("expires_at")
            ).also {
                require(it.accessToken.isNotBlank() && it.refreshToken.isNotBlank())
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val refreshMutex = Mutex()
        const val REFRESH_LEEWAY_SECONDS = 30L
        const val TIMEOUT_MS = 15_000
        const val LOG_TAG = "ScannerTrackerApi"
    }
}

class SessionExpiredException(
    message: String = "Your session has expired. Please sign in again."
) : IOException(message)
