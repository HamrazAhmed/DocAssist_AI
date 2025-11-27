package com.example.engine

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

enum class LockMethod(val displayName: String) {
    PIN("PIN Only"),
    BIOMETRIC("Biometric"),
    PIN_AND_BIOMETRIC("PIN + Biometric")
}

enum class LockTimeout(val displayName: String, val millis: Long) {
    EVERY_OPEN("Every time app opens", 0L),
    ONE_MINUTE("After 1 minute", 60_000L),
    FIVE_MINUTES("After 5 minutes", 300_000L),
    FIFTEEN_MINUTES("After 15 minutes", 900_000L),
    ON_BACKGROUND("After app is backgrounded", 0L),
    NEVER("Never", Long.MAX_VALUE)
}

class SecurityManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("vault_security_prefs", Context.MODE_PRIVATE)

    var isLockEnabled: Boolean
        get() = prefs.getBoolean("lock_enabled", false)
        set(value) = prefs.edit().putBoolean("lock_enabled", value).apply()

    var lockMethod: LockMethod
        get() = LockMethod.valueOf(prefs.getString("lock_method", LockMethod.PIN.name) ?: LockMethod.PIN.name)
        set(value) = prefs.edit().putString("lock_method", value.name).apply()

    var lockTimeout: LockTimeout
        get() = LockTimeout.valueOf(prefs.getString("lock_timeout", LockTimeout.FIVE_MINUTES.name) ?: LockTimeout.FIVE_MINUTES.name)
        set(value) = prefs.edit().putString("lock_timeout", value.name).apply()

    var hideSensitivePreviews: Boolean
        get() = prefs.getBoolean("hide_sensitive_previews", true)
        set(value) = prefs.edit().putBoolean("hide_sensitive_previews", value).apply()

    var failedAttempts: Int
        get() = prefs.getInt("failed_attempts", 0)
        set(value) = prefs.edit().putInt("failed_attempts", value).apply()

    var lockedUntil: Long
        get() = prefs.getLong("locked_until", 0L)
        set(value) = prefs.edit().putLong("locked_until", value).apply()

    private var lastActiveAt: Long = System.currentTimeMillis()
    var isAppUnlocked: Boolean = !isLockEnabled

    fun setPin(pin: String) {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val saltStr = Base64.getEncoder().encodeToString(salt)
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putString("pin_salt", saltStr)
            .putString("pin_hash", hash)
            .apply()
        isLockEnabled = true
        isAppUnlocked = true
    }

    fun hasPinSet(): Boolean {
        return prefs.getString("pin_hash", null) != null
    }

    fun verifyPin(pin: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < lockedUntil) {
            return false
        }

        val saltStr = prefs.getString("pin_salt", null) ?: return false
        val storedHash = prefs.getString("pin_hash", null) ?: return false
        val salt = Base64.getDecoder().decode(saltStr)
        val computedHash = hashPin(pin, salt)

        val matches = (computedHash == storedHash)
        if (matches) {
            failedAttempts = 0
            isAppUnlocked = true
            lastActiveAt = System.currentTimeMillis()
        } else {
            failedAttempts++
            if (failedAttempts >= 5) {
                // 30s lockout
                lockedUntil = now + 30_000L
            }
        }
        return matches
    }

    fun unlockWithBiometric() {
        failedAttempts = 0
        isAppUnlocked = true
        lastActiveAt = System.currentTimeMillis()
    }

    fun recordUserActivity() {
        lastActiveAt = System.currentTimeMillis()
    }

    fun shouldPromptLock(): Boolean {
        if (!isLockEnabled) return false
        if (isAppUnlocked) {
            val now = System.currentTimeMillis()
            val elapsed = now - lastActiveAt
            return when (lockTimeout) {
                LockTimeout.EVERY_OPEN -> false // checked on app resume/launch
                LockTimeout.NEVER -> false
                LockTimeout.ON_BACKGROUND -> false
                else -> elapsed >= lockTimeout.millis
            }
        }
        return true
    }

    fun onAppResume() {
        if (!isLockEnabled) {
            isAppUnlocked = true
            return
        }
        val elapsed = System.currentTimeMillis() - lastActiveAt
        if (lockTimeout == LockTimeout.EVERY_OPEN ||
            (lockTimeout != LockTimeout.NEVER && elapsed >= lockTimeout.millis)) {
            isAppUnlocked = false
        }
    }

    fun lockNow() {
        if (isLockEnabled) {
            isAppUnlocked = false
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }
}
