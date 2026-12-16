package com.snapcopy.app.debug

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// گزارش زنده عیب‌یابی: با ضربه اول ثبت شروع می‌شود، با ضربه دوم فایلش در دانلودها ذخیره می‌شود.
object DebugLog {

    private const val PREFS = "snapcopy"
    private const val KEY_RECORDING = "debug_recording"
    private const val KEY_LINES = "debug_lines"

    fun isRecording(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_RECORDING, false)
    }

    fun start(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_RECORDING, true)
            .putString(KEY_LINES, "")
            .apply()
        log(context, "ثبت گزارش شروع شد")
    }

    fun log(context: Context, message: String) {
        val prefs = prefs(context)
        if (!prefs.getBoolean(KEY_RECORDING, false)) return
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val existing = prefs.getString(KEY_LINES, "") ?: ""
        val updated = (existing + "[$time] $message\n").takeLast(60000)
        prefs.edit().putString(KEY_LINES, updated).apply()
    }

    fun lines(context: Context): String {
        return prefs(context).getString(KEY_LINES, "") ?: ""
    }

    // ثبت را تمام می‌کند و فایل گزارش را در پوشه دانلودها می‌گذارد؛ مسیر فایل را برمی‌گرداند.
    fun stopAndSave(context: Context): String? {
        log(context, "ثبت گزارش تمام شد")
        val content = buildString {
            appendLine("SnapCopy live report")
            appendLine(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
            appendLine()
            append(lines(context))
        }
        prefs(context).edit().putBoolean(KEY_RECORDING, false).apply()
        val fileName = "snapcopy-report-" +
            SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
        return saveToDownloads(context, fileName, content)
    }

    private fun saveToDownloads(context: Context, fileName: String, content: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    values
                ) ?: return null
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(content.toByteArray(Charsets.UTF_8))
                }
                "دانلودها / $fileName"
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: return null
                val file = File(dir, fileName)
                file.writeText(content, Charsets.UTF_8)
                file.absolutePath
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
