package com.rely.app.guardrail

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

enum class BiometricLockStatus(val label: String) {
    ACTIVE_DURING_FOCUS("After the screen turns off, unlock with PIN, pattern, or password"),
    READY("Ready — the next screen lock during Focus will require your PIN, pattern, or password"),
    NEEDS_ADMIN("Activate Rely Device Admin to enable strong unlock"),
    NEEDS_SECURE_LOCK("Set a phone PIN, pattern, or password in Android Settings first"),
    NEEDS_ADMIN_REACTIVATION("Re-activate Rely in Android Device admin apps to grant force-lock access"),
    DISABLED("Off")
}

/**
 * Uses the standard Device Admin force-lock policy. DevicePolicyManager.lockNow()
 * locks the device and Android requires strong authentication for the next unlock.
 * It does not attempt to modify biometric keyguard flags, which are owner-restricted.
 */
class FocusBiometricPolicyManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val keyguard = appContext.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val adminComponent = RelyDeviceAdminReceiver.componentName(appContext)

    fun isFeatureEnabledByUser(): Boolean = prefs.getBoolean(KEY_USER_ENABLED, false)

    fun setFeatureEnabledByUser(enabled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_USER_ENABLED, enabled)
            .apply()
    }

    fun disableFeatureAndRemoveAdmin() {
        setFeatureEnabledByUser(false)
        prefs.edit().remove(KEY_FORCE_LOCK_REJECTED).apply()
        if (isAdminActive()) {
            runCatching { dpm.removeActiveAdmin(adminComponent) }
        }
    }

    fun isAdminActive(): Boolean = dpm.isAdminActive(adminComponent)

    fun isDeviceSecure(): Boolean = keyguard.isDeviceSecure

    fun buildActivateAdminIntent(): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
        putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
        putExtra(
            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Allows Rely to lock the phone when its screen turns off during an active Focus session, requiring your PIN, pattern, or password for the next unlock."
        )
    }

    fun buildDeviceAdminSettingsIntent(): Intent = Intent(Settings.ACTION_SECURITY_SETTINGS)

    fun currentStatus(isFocusRunning: Boolean): BiometricLockStatus {
        if (prefs.getBoolean(KEY_FORCE_LOCK_REJECTED, false)) {
            return BiometricLockStatus.NEEDS_ADMIN_REACTIVATION
        }
        if (!isFeatureEnabledByUser()) return BiometricLockStatus.DISABLED
        if (!isDeviceSecure()) return BiometricLockStatus.NEEDS_SECURE_LOCK
        if (!isAdminActive()) return BiometricLockStatus.NEEDS_ADMIN
        return if (isFocusRunning) BiometricLockStatus.ACTIVE_DURING_FOCUS else BiometricLockStatus.READY
    }

    /**
     * Locks the phone only when the user enabled this feature and the device has
     * both a secure credential and active Rely Device Admin. A rejected policy
     * disables the toggle and gives the user a clear reactivation instruction.
     */
    fun lockForStrongAuthentication(): Boolean {
        if (!isFeatureEnabledByUser() || !isAdminActive() || !isDeviceSecure()) return false
        return try {
            dpm.lockNow()
            prefs.edit().remove(KEY_FORCE_LOCK_REJECTED).apply()
            true
        } catch (_: SecurityException) {
            prefs.edit()
                .putBoolean(KEY_USER_ENABLED, false)
                .putBoolean(KEY_FORCE_LOCK_REJECTED, true)
                .apply()
            false
        }
    }

    /** Called when Android reports that the user activated Rely Device Admin again. */
    fun onAdminEnabled() {
        prefs.edit().remove(KEY_FORCE_LOCK_REJECTED).apply()
    }

    fun onAdminDisabled() {
        prefs.edit().remove(KEY_FORCE_LOCK_REJECTED).apply()
    }

    private companion object {
        const val PREFS_NAME = "rely_biometric_policy_prefs"
        const val KEY_USER_ENABLED = "biometric_lock_during_focus_enabled"
        const val KEY_FORCE_LOCK_REJECTED = "force_lock_policy_rejected"
    }
}
