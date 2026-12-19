package com.snapcopy.app.pro

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.snapcopy.app.MainActivity
import com.snapcopy.app.R
import com.snapcopy.app.data.RecordsDb

// یادآور پرو: سر وقت، اعلان رکورد را نشان می‌دهد.
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    "reminders", "یادآورها", NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = intent.getStringExtra("text") ?: ""
        val notification = NotificationCompat.Builder(context, "reminders")
            .setSmallIcon(R.drawable.ic_stat_snapcopy)
            .setContentTitle("⏰ " + (intent.getStringExtra("title") ?: "یادآور اسنپ‌کپی"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // شناسه از خود رکورد می‌آید؛ شناسهٔ زمانی قبلی هر ۱۰۰ ثانیه
        // تکرار می‌شد و یادآور تازه، قبلی را پاک می‌کرد.
        var id = intent.getIntExtra("id", 0)
        if (id == 0) id = (System.currentTimeMillis() % 100000).toInt() + 1
        manager.notify(id, notification)
        // یادآور انجام شد؛ دیگر در پنل فعال نشان داده نمی‌شود.
        intent.getStringExtra("value")?.let { value ->
            if (value.isNotBlank()) RecordsDb(context).setReminder(value, 0L)
        }
    }
}
