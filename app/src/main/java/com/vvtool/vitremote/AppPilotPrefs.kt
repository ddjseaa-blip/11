package com.vvtool.vitremote

import android.content.Context
import java.util.UUID

object AppPilotPrefs {
    private const val FILE = "apppilot_prefs"
    private const val DEVICE_ID_KEY = "apppilot_device_id"
    private const val REMOTE_TARGET_KEY = "apppilot_remote_target"
    private const val DETECTION_TARGET_KEY = "apppilot_detection_target"
    private const val FEATURE_PREFIX = "feature_"
    
    // Feature 4 - Physical Block
    private const val PHYSICAL_BLOCK_ENABLED = "physical_block_enabled"
    private const val PHYSICAL_BLOCK_TARGET = "physical_block_target"
    private const val PHYSICAL_BLOCK_RECOVERY = "physical_block_recovery"
    
    // Feature 7 - Task Automation
    private const val FEATURE7_ENABLED = "feature7_enabled"
    
    // Kiosk Mode
    private const val KIOSK_ENABLED = "kiosk_enabled"
    private const val KIOSK_TARGET = "kiosk_target"
    
    // Feature 8/9 Targets
    private const val FEATURE8_TARGET = "feature8_target"
    private const val FEATURE9_TARGET = "feature9_target"

    fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        var id = prefs.getString(DEVICE_ID_KEY, null)
        if (id == null) {
            id = UUID.randomUUID().toString().take(12)
            prefs.edit().putString(DEVICE_ID_KEY, id).apply()
        }
        return id
    }

    fun remoteTarget(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(REMOTE_TARGET_KEY, "") ?: ""

    fun setRemoteTarget(context: Context, target: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(REMOTE_TARGET_KEY, target).apply()
    }

    fun detectionTarget(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(DETECTION_TARGET_KEY, "") ?: ""

    fun setDetectionTarget(context: Context, target: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(DETECTION_TARGET_KEY, target).apply()
    }

    /** ★★★ ALL FEATURES ON BY DEFAULT ★★★ */
    fun featureEnabled(context: Context, feature: Int, defaultValue: Boolean = true): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(FEATURE_PREFIX + feature, true) // ★★★ DEFAULT TRUE ★★★

    fun setFeatureEnabled(context: Context, feature: Int, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(FEATURE_PREFIX + feature, enabled).apply()
    }

    fun physicalBlockEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(PHYSICAL_BLOCK_ENABLED, false)

    fun setPhysicalBlockEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(PHYSICAL_BLOCK_ENABLED, enabled).apply()
    }

    fun physicalBlockTarget(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(PHYSICAL_BLOCK_TARGET, "") ?: ""

    fun setPhysicalBlockTarget(context: Context, target: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(PHYSICAL_BLOCK_TARGET, target).apply()
    }

    fun physicalBlockRecoveryEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(PHYSICAL_BLOCK_RECOVERY, true)

    fun setPhysicalBlockRecoveryOff(context: Context) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(PHYSICAL_BLOCK_RECOVERY, false).apply()
    }

    fun feature7Enabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(FEATURE7_ENABLED, false)

    fun setFeature7Enabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(FEATURE7_ENABLED, enabled).apply()
    }

    fun kioskProtectionEnabled(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KIOSK_ENABLED, false)

    fun setKioskProtectionEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putBoolean(KIOSK_ENABLED, enabled).apply()
    }

    fun kioskTarget(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(KIOSK_TARGET, "") ?: ""

    fun setKioskTarget(context: Context, target: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KIOSK_TARGET, target).apply()
    }

    fun feature8Target(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(FEATURE8_TARGET, "") ?: ""

    fun setFeature8Target(context: Context, target: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(FEATURE8_TARGET, target).apply()
    }

    fun feature9Target(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getString(FEATURE9_TARGET, "") ?: ""

    fun setFeature9Target(context: Context, target: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(FEATURE9_TARGET, target).apply()
    }
}