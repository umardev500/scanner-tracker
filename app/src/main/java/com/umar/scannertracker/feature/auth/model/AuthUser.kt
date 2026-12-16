package com.umar.scannertracker.feature.auth.model

data class AuthUser(
    val id: Int,
    val name: String,
    val username: String,
    val email: String,
    val bio: String,
    val phone: String,
    val jobTitle: String,
    val roles: List<AuthRole>,
    val permissions: List<String>
)

data class AuthRole(
    val id: Int,
    val name: String
)
