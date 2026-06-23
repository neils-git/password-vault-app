package com.example.data.prefs

import android.content.Context
import android.content.SharedPreferences

class SecurityPrefs(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("secure_vault_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SALT = "master_pwd_salt"
        private const val KEY_VERIFICATION = "master_pwd_verification"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_ADMOB_BANNER_ID = "admob_banner_id"
        private const val KEY_THEME_MODE = "theme_mode" // "SYSTEM", "LIGHT", "DARK"
        private const val KEY_LAST_SYNC_TIME = "last_sync_time"
        private const val KEY_SYNC_SERVER = "sync_server"
        private const val KEY_SYNC_AUTOSAVE = "sync_autosave"
    }

    /**
     * Check if a master password has already been registered.
     */
    fun hasMasterPassword(): Boolean {
        return getSalt() != null && getVerification() != null
    }

    /**
     * Set up the initial security credential metadata.
     */
    fun saveCredentials(saltBase64: String, verificationBase64: String) {
        prefs.edit()
            .putString(KEY_SALT, saltBase64)
            .putString(KEY_VERIFICATION, verificationBase64)
            .apply()
    }

    fun getSalt(): String? = prefs.getString(KEY_SALT, null)
    fun getVerification(): String? = prefs.getString(KEY_VERIFICATION, null)

    fun isBiometricEnabled(): Boolean = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun getAdmobBannerId(): String = prefs.getString(KEY_ADMOB_BANNER_ID, "ca-app-pub-3940256099942544/6300978111") ?: "ca-app-pub-3940256099942544/6300978111"
    fun setAdmobBannerId(id: String) {
        prefs.edit().putString(KEY_ADMOB_BANNER_ID, id).apply()
    }

    fun getThemeMode(): String = prefs.getString(KEY_THEME_MODE, "SYSTEM") ?: "SYSTEM"
    fun setThemeMode(mode: String) {
        prefs.edit().putString(KEY_THEME_MODE, mode).apply()
    }

    fun getLastSyncTime(): Long = prefs.getLong(KEY_LAST_SYNC_TIME, 0L)
    fun setLastSyncTime(time: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_TIME, time).apply()
    }

    fun getSyncServer(): String = prefs.getString(KEY_SYNC_SERVER, "https://secure-sync.vault-community.org/api/v1") ?: ""
    fun setSyncServer(server: String) {
        prefs.edit().putString(KEY_SYNC_SERVER, server).apply()
    }

    fun isSyncAutosaveEnabled(): Boolean = prefs.getBoolean(KEY_SYNC_AUTOSAVE, true)
    fun setSyncAutosaveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SYNC_AUTOSAVE, enabled).apply()
    }

    fun clearAllCredentials() {
        prefs.edit()
            .remove(KEY_SALT)
            .remove(KEY_VERIFICATION)
            .remove(KEY_BIOMETRIC_ENABLED)
            .apply()
    }
}
