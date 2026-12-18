package com.snapcopy.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.snapcopy.app.MainActivity
import com.snapcopy.app.R

// ویجت جمع‌وجور صفحهٔ اصلی: وضعیت نگهبان و آخرین شکار، با باز کردن و جستجو.
class SnapCopyWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildViews(context))
        }
    }

    companion object {
        fun updateAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, SnapCopyWidget::class.java)
                )
                ids.forEach { id ->
                    manager.updateAppWidget(id, buildViews(context))
                }
            } catch (e: Exception) {
                // اگر ویجتی روی صفحهٔ اصلی نباشد، کاری لازم نیست.
            }
        }

        private fun buildViews(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            val watcherOn = prefs.getBoolean("watcher_enabled", true) &&
                prefs.getBoolean("watcher_ready", false)
            val watcherPaused = watcherOn && prefs.getBoolean("watcher_paused", false)
            val lastResult = prefs.getString("last_result", "") ?: ""

            val views = RemoteViews(context.packageName, R.layout.widget_snapcopy)
            views.setTextViewText(
                R.id.widget_status,
                when {
                    watcherPaused -> "● نگهبان متوقفه"
                    watcherOn -> "● نگهبان روشنه"
                    else -> "○ نگهبان خاموشه"
                }
            )
            views.setTextColor(
                R.id.widget_status,
                when {
                    watcherPaused -> 0xFFFACC15.toInt()
                    watcherOn -> 0xFF4ADE80.toInt()
                    else -> 0xFF94A3B8.toInt()
                }
            )
            val lastCatch = lastResult
                .replace("\n", " · ")
                .replace(Regex("\\s+"), " ")
                .trim()
            views.setTextViewText(
                R.id.widget_last_catch,
                // نشانهٔ راست‌به‌چپ جلوی به‌هم‌ریختن متن مخلوط فارسی و لاتین را می‌گیرد.
                "\u200F" + if (lastCatch.isBlank()) {
                    "منتظر اولین شکارم"
                } else if (lastCatch.length > 52) {
                    lastCatch.take(52).trimEnd() + "…"
                } else {
                    lastCatch
                }
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                openAppIntent(context, search = false, requestCode = 41)
            )
            views.setOnClickPendingIntent(
                R.id.widget_open,
                openAppIntent(context, search = false, requestCode = 42)
            )
            views.setOnClickPendingIntent(
                R.id.widget_search,
                openAppIntent(context, search = true, requestCode = 43)
            )
            return views
        }

        private fun openAppIntent(
            context: Context,
            search: Boolean,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (search) putExtra(MainActivity.EXTRA_OPEN_SEARCH, true)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
