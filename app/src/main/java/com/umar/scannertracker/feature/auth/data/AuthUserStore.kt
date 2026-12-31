package com.umar.scannertracker.feature.auth.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import com.umar.scannertracker.feature.auth.model.AuthRole
import com.umar.scannertracker.feature.auth.model.AuthUser
import org.json.JSONArray
import org.json.JSONObject

/** Persists the profile and access information returned by GET /auth/me. */
@Singleton
class AuthUserStore @Inject constructor(@ApplicationContext context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun save(user: AuthUser) {
        val roles = JSONArray().apply {
            user.roles.forEach { role ->
                put(JSONObject().put("id", role.id).put("name", role.name))
            }
        }
        val json = JSONObject()
            .put("id", user.id)
            .put("name", user.name)
            .put("username", user.username)
            .put("email", user.email)
            .put("bio", user.bio)
            .put("phone", user.phone)
            .put("job_title", user.jobTitle)
            .put("roles", roles)
            .put("permissions", JSONArray(user.permissions))

        preferences.edit().putString(KEY_USER, json.toString()).apply()
    }

    fun get(): AuthUser? {
        val storedJson = preferences.getString(KEY_USER, null) ?: return null
        return runCatching {
            val json = JSONObject(storedJson)
            val rolesJson = json.optJSONArray("roles") ?: JSONArray()
            val roles = List(rolesJson.length()) { index ->
                rolesJson.getJSONObject(index).let { role ->
                    AuthRole(id = role.optInt("id"), name = role.optString("name"))
                }
            }
            val permissionsJson = json.optJSONArray("permissions") ?: JSONArray()
            val permissions = List(permissionsJson.length()) { index ->
                permissionsJson.getString(index)
            }

            AuthUser(
                id = json.optInt("id"),
                name = json.optString("name"),
                username = json.optString("username"),
                email = json.optString("email"),
                bio = json.optString("bio"),
                phone = json.optString("phone"),
                jobTitle = json.optString("job_title"),
                roles = roles,
                permissions = permissions
            )
        }.getOrNull()
    }

    fun clear() {
        preferences.edit().remove(KEY_USER).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "auth_user"
        const val KEY_USER = "profile"
    }
}
