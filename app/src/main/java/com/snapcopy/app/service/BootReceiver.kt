package com.snapcopy.app.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.snapcopy.app.debug.DebugLog
import com.snapcopy.app.widget.SnapCopyWidget

// بعد از روشن شدن گوشی یا به‌روزرسانی برنامه، اگر نگهبان روشن بوده و
// دسترسی‌های اصلی کامل‌اند، خودش دوباره شروع می‌شود.
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.QUICKBOOT_POWERON"
        ) {
            return
        }

        val prefs = context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
        val shouldRun = prefs.getBoolean("onboarding_done", false) &&
            prefs.getBoolean("watcher_enabled", true)
        if (!shouldRun) {
            DebugLog.log(context, "بعد از روشن شدن گوشی نگهبان شروع نشد: خاموش بود")
            SnapCopyWidget.updateAll(context)
            return
        }
        if (!hasEssentialPermissions(context)) {
            DebugLog.log(context, "بعد از روشن شدن گوشی نگهبان شروع نشد: دسترسی ناقص بود")
            prefs.edit().putBoolean("watcher_ready", false).apply()
            SnapCopyWidget.updateAll(context)
            return
        }

        try {
            prefs.edit().putBoolean("watcher_ready", false).apply()
            ContextCompat.startForegroundService(
                context,
                Intent(context, ScreenshotService::class.java)
            )
            DebugLog.log(context, "نگهبان بعد از روشن شدن گوشی شروع شد")
        } catch (e: Exception) {
            DebugLog.log(context, "شروع نگهبان بعد از روشن شدن گوشی خطا داد: ${e.message}")
            prefs.edit().putBoolean("watcher_ready", false).apply()
            SnapCopyWidget.updateAll(context)
        }
    }

    private fun hasEssentialPermissions(context: Context): Boolean {
        val galleryPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val galleryGranted = ContextCompat.checkSelfPermission(
            context, galleryPermission
        ) == PackageManager.PERMISSION_GRANTED
        val notificationsGranted =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        return galleryGranted && notificationsGranted && Settings.canDrawOverlays(context)
    }
}
