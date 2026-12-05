package com.rely.app.guardrail

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rely.app.data.RelyStorage
import com.rely.app.domain.SessionPhase

/** Restarts the foreground monitor for an enabled Focus strong-auth feature after reboot. */
class BootRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED ||
            intent?.action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) {
            val policy = FocusBiometricPolicyManager(context)
            val session = RelyStorage(context).loadActiveSession()
            if (session?.phase == SessionPhase.FOCUS && !session.isPaused &&
                policy.isFeatureEnabledByUser() && policy.isAdminActive() && policy.isDeviceSecure()
            ) {
                GuardrailMonitorService.start(context)
            }
        }
    }
}
