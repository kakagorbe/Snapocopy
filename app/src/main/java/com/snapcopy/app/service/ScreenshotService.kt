package com.snapcopy.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.snapcopy.app.MainActivity
import com.snapcopy.app.R

// نگهبان اسکرین‌شات: در پس‌زمینه می‌ماند و هر اسکرین‌شات جدیدی را همان لحظه شکار می‌کند.
class ScreenshotService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastSeenId: Long = -1L

    private val observer = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            checkLatestImage()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startAsForeground()
        lastSeenId = queryLatestImage()?.id ?: -1L
        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(observer)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val notification = NotificationCompat.Builder(this, CHANNEL_WATCHER)
            .setSmallIcon(R.drawable.ic_stat_snapcopy)
            .setContentTitle("اسنپ‌کپی آماده است")
            .setContentText("اسکرین‌شات‌های جدید خودکار شکار و مرتب می‌شوند")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_WATCHER,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_WATCHER, notification)
        }
    }

    private fun checkLatestImage() {
        val latest = queryLatestImage() ?: return
        if (latest.id == lastSeenId) return
        lastSeenId = latest.id
        val nowSeconds = System.currentTimeMillis() / 1000
        val isRecent = nowSeconds - latest.dateAdded <= 20
        if (isRecent && latest.isScreenshot) {
            onScreenshotCaught(latest)
        }
    }

    private fun onScreenshotCaught(image: LatestImage) {
        mainHandler.post {
            Toast.makeText(this, "اسکرین‌شات جدید شکار شد", Toast.LENGTH_SHORT).show()
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_CAUGHT)
            .setSmallIcon(R.drawable.ic_stat_snapcopy)
            .setContentTitle("اسکرین‌شات جدید شکار شد")
            .setContentText(image.name)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent())
            .build()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_CAUGHT, notification)
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_WATCHER,
                "نگهبان اسکرین‌شات",
                NotificationManager.IMPORTANCE_LOW
            )
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_CAUGHT,
                "اسکرین‌شات شکارشده",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    private data class LatestImage(
        val id: Long,
        val name: String,
        val dateAdded: Long,
        val isScreenshot: Boolean
    )

    private fun queryLatestImage(): LatestImage? {
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.RELATIVE_PATH,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED
        )
        return try {
            contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                MediaStore.Images.Media.DATE_ADDED + " DESC"
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return null
                val path = cursor.getString(2) ?: ""
                val bucket = cursor.getString(3) ?: ""
                LatestImage(
                    id = cursor.getLong(0),
                    name = cursor.getString(1) ?: "اسکرین‌شات",
                    dateAdded = cursor.getLong(4),
                    isScreenshot = path.contains("Screenshot", ignoreCase = true) ||
                        bucket.contains("Screenshot", ignoreCase = true)
                )
            }
        } catch (e: SecurityException) {
            null
        }
    }

    companion object {
        private const val CHANNEL_WATCHER = "screenshot_watcher"
        private const val CHANNEL_CAUGHT = "screenshot_caught"
        private const val NOTIFICATION_WATCHER = 1001
        private const val NOTIFICATION_CAUGHT = 1002
    }
}
