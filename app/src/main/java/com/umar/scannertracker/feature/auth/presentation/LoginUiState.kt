package com.umar.scannertracker.feature.auth.presentation

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val usernameError: String? = null,
    val passwordError: String? = null,
    val formError: String? = null,
    val isLoading: Boolean = false,
    val isRestoringSession: Boolean = true
)
