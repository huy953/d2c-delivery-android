package com.example.drinkapp.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Lưu trữ JWT accessToken, role và thông tin hồ sơ người dùng bằng SharedPreferences.
 */
class TokenStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveSession(auth: AuthResponse) {
        prefs.edit()
            .putString(KEY_TOKEN, auth.accessToken)
            .putString(KEY_ROLE, auth.role)
            .putString(KEY_FULL_NAME, auth.fullName)
            .putString(KEY_PHONE, auth.phone)
            .putString(KEY_ADDRESS, auth.address)
            .apply()
    }

    fun getToken(): String? = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun getRole(): String? = prefs.getString(KEY_ROLE, null)?.takeIf { it.isNotBlank() }

    fun getFullName(): String = prefs.getString(KEY_FULL_NAME, "") ?: ""

    fun getPhone(): String = prefs.getString(KEY_PHONE, "") ?: ""

    fun getAddress(): String = prefs.getString(KEY_ADDRESS, "") ?: ""

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "d2c_auth_prefs"
        private const val KEY_TOKEN = "access_token"
        private const val KEY_ROLE = "user_role"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_PHONE = "phone"
        private const val KEY_ADDRESS = "address"
    }
}

