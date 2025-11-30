package com.example.engine

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.SyncStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UserProfile(
    val email: String,
    val name: String,
    val pictureUrl: String? = null,
    val isLocalOnly: Boolean = false
)

class SyncManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("vault_sync_prefs", Context.MODE_PRIVATE)

    var isOnboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) = prefs.edit().putBoolean("onboarding_done", value).apply()

    var isGoogleConnected: Boolean
        get() = prefs.getBoolean("google_connected", false)
        set(value) = prefs.edit().putBoolean("google_connected", value).apply()

    var userEmail: String
        get() = prefs.getString("user_email", "user@example.com") ?: "user@example.com"
        set(value) = prefs.edit().putString("user_email", value).apply()

    var userName: String
        get() = prefs.getString("user_name", "Vault User") ?: "Vault User"
        set(value) = prefs.edit().putString("user_name", value).apply()

    var isLocalOnlyMode: Boolean
        get() = prefs.getBoolean("local_only_mode", false)
        set(value) = prefs.edit().putBoolean("local_only_mode", value).apply()

    var isAutoBackupEnabled: Boolean
        get() = prefs.getBoolean("auto_backup_enabled", true)
        set(value) = prefs.edit().putBoolean("auto_backup_enabled", value).apply()

    var isWifiOnlyEnabled: Boolean
        get() = prefs.getBoolean("wifi_only_enabled", true)
        set(value) = prefs.edit().putBoolean("wifi_only_enabled", value).apply()

    var lastBackupTime: Long
        get() = prefs.getLong("last_backup_time", 0L)
        set(value) = prefs.edit().putLong("last_backup_time", value).apply()

    var pendingSyncCount: Int
        get() = prefs.getInt("pending_sync_count", 0)
        set(value) = prefs.edit().putInt("pending_sync_count", value).apply()

    fun getProfile(): UserProfile {
        return UserProfile(
            email = userEmail,
            name = userName,
            isLocalOnly = isLocalOnlyMode
        )
    }

    fun saveSession(email: String, name: String, localOnly: Boolean) {
        prefs.edit()
            .putBoolean("google_connected", !localOnly)
            .putString("user_email", email)
            .putString("user_name", name)
            .putBoolean("local_only_mode", localOnly)
            .putBoolean("onboarding_done", true)
            .apply()
    }

    fun signOut(keepData: Boolean) {
        prefs.edit()
            .putBoolean("google_connected", false)
            .putBoolean("local_only_mode", true)
            .apply()
    }

    fun getLastBackupFormatted(): String {
        return if (lastBackupTime > 0) {
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(lastBackupTime))
        } else {
            "Not backed up yet"
        }
    }
}
