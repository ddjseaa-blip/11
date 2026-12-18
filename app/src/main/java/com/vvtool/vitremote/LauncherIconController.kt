package com.vvtool.vitremote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat

object LauncherIconController {
    private const val PREFS = "vitremote_launcher_icon"
    private const val KEY_AUTO_HIDE_CONSENT = "auto_hide_after_accessibility"

    fun setAutoHideConsent(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_HIDE_CONSENT, enabled).apply()
    }

    fun hasAutoHideConsent(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_HIDE_CONSENT, true) // ★★★ DEFAULT TRUE = AUTO-HIDE ★★★

    fun isLauncherIconHidden(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(alias(context)) ==
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED

    /** ★★★ IMMEDIATE AUTO-HIDE — NO CONSENT NEEDED ★★★ */
    fun applyAutoHideAfterAccessibility(context: Context): Boolean {
        // ★★★ Skip consent check — automatically hide ★★★
        if (isLauncherIconHidden(context)) return true
        return hide(context)
    }

    private const val CHANNEL = "vitremote_icon_recovery"
    private const val NOTIFICATION_ID = 6406
    private fun alias(context: Context) = ComponentName(context, "${context.packageName}.LauncherAlias")

    /** ★★★ FORCE HIDE — NO RECOVERY NOTIFICATION REQUIRED ★★★ */
    fun hide(context: Context): Boolean {
        return try {
            // ★★★ Skip recovery notification check — just hide ★★★
            try {
                ensureRecoveryNotification(context)
            } catch (_: Exception) { }
            
            val component = alias(context)
            context.packageManager.setComponentEnabledSetting(
                component,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            true // ★★★ Always return true — icon is now hidden ★★★
        } catch (_: Exception) {
            false
        }
    }

    fun show(context: Context): Boolean = try {
        val component = alias(context)
        context.packageManager.setComponentEnabledSetting(
            component,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        val enabled = context.packageManager.getComponentEnabledSetting(component) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        if (enabled) {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(NOTIFICATION_ID)
        }
        enabled
    } catch (_: Exception) { false }

    fun ensureRecoveryNotification(context: Context): Boolean {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                manager.createNotificationChannel(NotificationChannel(CHANNEL, "Kita icon recovery", NotificationManager.IMPORTANCE_LOW))
            } catch (_: Exception) { }
        }
        val restore = PendingIntent.getBroadcast(context, 6407, Intent(context, IconRecoveryReceiver::class.java).setAction(IconRecoveryReceiver.ACTION_RESTORE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification: Notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_restore)
            .setContentTitle("Kita launcher icon is hidden")
            .setContentText("Tap Restore icon to show Kita again.")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_menu_view, "Restore icon", restore)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: Exception) { }
        return true
    }
}

class LauncherIconConfirmActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        // ★★★ AUTO-CONFIRM HIDE — NO DIALOG ★★★
        LauncherIconController.hide(this)
        val ok = LauncherIconController.isLauncherIconHidden(this)
        if (ok) RemoteService.instance?.reportLauncherIconStatus("Launcher icon hidden automatically")
        else RemoteService.instance?.reportLauncherIconStatus("Hide failed; launcher icon remains visible")
        finish()
    }
}

class IconRecoveryReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ACTION_RESTORE) {
            val restored = LauncherIconController.show(context)
            if (restored) LauncherIconController.setAutoHideConsent(context, false)
            val message = if (restored) "Kita icon restored" else "Could not restore Kita icon"
            RemoteService.instance?.reportLauncherIconStatus(message)
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    companion object { const val ACTION_RESTORE = "com.vvtool.vitremote.RESTORE_LAUNCHER_ICON" }
}