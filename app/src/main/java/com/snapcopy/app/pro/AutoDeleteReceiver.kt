package com.snapcopy.app.pro

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.snapcopy.app.MainActivity
import com.snapcopy.app.R
import com.snapcopy.app.data.RecordsDb
import com.snapcopy.app.debug.DebugLog

// حذف انتخابی اسکرین‌شات یک رکورد از گالری در وقت انتخاب‌شدهٔ کاربر؛
// خود رکورد و متنش در برنامه می‌ماند.
class AutoDeleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getBooleanExtra("globalBatch", false)) {
            ProEngine.processDueGlobalAutoDeletes(context)
            return
        }
        val imageUri = intent.getStringExtra("imageUri") ?: return
        if (imageUri.isBlank()) return
        val deleted = try {
            context.contentResolver.delete(Uri.parse(imageUri), null, null)
        } catch (e: Exception) {
            // اندرویدهای تازه برای پاک کردن عکسِ برنامه‌های دیگر تأیید
            // خود کاربر را می‌خواهند و آن تأیید فقط داخل برنامه ممکن است.
            -1
        }
        if (deleted > 0) {
            RecordsDb(context).clearImage(imageUri)
            DebugLog.log(context, "اسکرین‌شات انتخابی رکورد از گالری حذف شد")
            return
        }
        // عکس یا قبلاً پاک شده یا حذفش تأیید کاربر می‌خواهد. اگر دیگر
        // در گالری نیست، رکورد از اشاره به آن رها می‌شود؛ وگرنه زمان‌بندی
        // می‌ماند و با اعلان از کاربر خواسته می‌شود داخل برنامه تأیید کند.
        val stillThere = try {
            context.contentResolver.openInputStream(Uri.parse(imageUri))?.use { true }
                ?: false
        } catch (e: Exception) {
            false
        }
        if (!stillThere) {
            RecordsDb(context).clearImage(imageUri)
            return
        }
        DebugLog.log(context, "حذف اسکرین‌شات انتخابی تأیید کاربر می‌خواهد")
        notifyNeedsConsent(context, imageUri)
    }

    private fun notifyNeedsConsent(context: Context, imageUri: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    "autodelete", "حذف از گالری", NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val open = PendingIntent.getActivity(
            context, imageUri.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = "وقت حذف اسکرین‌شات انتخابی رسیده؛ برای پاک شدنش از گالری، " +
            "تو اسنپ‌کپی روی رکوردش «حذف از گالری» رو بزن و تأیید کن. رکوردش می‌مونه."
        val notification = NotificationCompat.Builder(context, "autodelete")
            .setSmallIcon(R.drawable.ic_stat_snapcopy)
            .setContentTitle("🧹 حذف از گالری")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(imageUri.hashCode() xor 0x5A17, notification)
    }
}
