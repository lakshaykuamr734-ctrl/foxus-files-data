package com.example.lock

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Standard Android DeviceAdminReceiver for FocusForest.
 *
 * When provisioned as a Device Owner or Kiosk profile controller (e.g. via:
 * `adb shell dpm set-device-owner com.aistudio.focusforest.app/.lock.FocusDeviceAdminReceiver`),
 * this allows FocusForest to legitimately whitelist itself for true, escape-proof
 * Lock Task mode during deep work sessions.
 */
class FocusDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Toast.makeText(context, "FoXus Uninstall Protection activated", Toast.LENGTH_SHORT).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val cfg = com.example.blocking.BlockerPrefsStore.loadConfig(context)
        return if (cfg.isFocusSessionActive && cfg.isStrictMode) {
            "FoXus Strict Focus Mode is currently running. Please finish your focus session before deactivating uninstall protection."
        } else {
            "Deactivating FoXus Device Admin disables strict uninstall protection during focus sessions."
        }
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }

    override fun onLockTaskModeEntering(context: Context, intent: Intent, pkg: String) {
        super.onLockTaskModeEntering(context, intent, pkg)
    }

    override fun onLockTaskModeExiting(context: Context, intent: Intent) {
        super.onLockTaskModeExiting(context, intent)
    }
}
