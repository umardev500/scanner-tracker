package com.umar.scannertracker.feature.password_reset.presentation

data class ChangePasswordUiState(
    val currentPassword: String = "",
    val currentPasswordError: String? = null,
    val newPassword: String = "",
    val newPasswordError: String? = null,
    val confirmPassword: String = "",
    val confirmPasswordError: String? = null,
    val isLoading: Boolean = false,
    val formError: String? = null,
    val isSuccess: Boolean = false
) {
    val canSubmit: Boolean
        get() = !isLoading &&
            currentPassword.isNotBlank() &&
            newPassword.isNotBlank() &&
            confirmPassword.isNotBlank()
}
