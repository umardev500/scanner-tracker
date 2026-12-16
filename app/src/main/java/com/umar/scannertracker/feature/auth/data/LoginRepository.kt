package com.umar.scannertracker.feature.auth.data

import kotlinx.coroutines.delay

/** Outcomes from the simulated sign-in flow. Replace this implementation with the API later. */
sealed interface LoginResult {
    data object AccountNotFound : LoginResult
    data object DeviceRegistered : LoginResult
    data object DeviceNotRegistered : LoginResult
    data object SetupNotAllowed : LoginResult
    data object SetupAllowed : LoginResult
}

fun interface LoginRepository {
    suspend fun signIn(username: String, password: String): LoginResult
}

class FakeLoginRepository : LoginRepository {
    override suspend fun signIn(username: String, password: String): LoginResult {
        delay(SIMULATED_RESPONSE_DELAY_MS)

        return when (username.trim().lowercase()) {
            "notfound" -> LoginResult.AccountNotFound
            "registered" -> LoginResult.DeviceRegistered
            "unregistered" -> LoginResult.DeviceNotRegistered
            "blocked", "unauthorized" -> LoginResult.SetupNotAllowed
            else -> LoginResult.SetupAllowed
        }
    }

    private companion object {
        const val SIMULATED_RESPONSE_DELAY_MS = 700L
    }
}
