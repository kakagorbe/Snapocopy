package com.snapcopy.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.snapcopy.app.CopyActivity
import com.snapcopy.app.MainActivity
import com.snapcopy.app.brain.TextBrain
import com.snapcopy.app.debug.DebugLog
import com.snapcopy.app.R

// نگهبان اسکرین‌شات: در پس‌زمینه می‌ماند و هر اسکرین‌شات جدیدی را همان لحظه شکار می‌کند.
class ScreenshotService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastSeenId: Long = -1L
    private var watcherAlive = false

    // خبر شکار روی همان اعلان ثابت نگهبان نوشته می‌شود و بعد از چند ثانیه
    // همان اعلان به حالت اصلی «نگهبان روشنه» برمی‌گردد؛ اعلان جدا ساخته نمی‌شود.
    private val restoreWatcherNotification = Runnable {
        if (!watcherAlive) return@Runnable
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_WATCHER, watcherNotification())
    }

    private fun scheduleWatcherRestore(delayMs: Long) {
        mainHandler.removeCallbacks(restoreWatcherNotification)
        mainHandler.postDelayed(restoreWatcherNotification, delayMs)
    }

    // بعضی گوشی‌ها خبر تغییر گالری را دیر می‌دهند؛ هر دو ثانیه هم خودمان سرک می‌کشیم.
    private val pollRunnable = object : Runnable {
        override fun run() {
            checkLatestImage()
            mainHandler.postDelayed(this, 2000L)
        }
    }

    private val observer = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            DebugLog.log(this@ScreenshotService, "تغییر در گالری دیده شد")
            checkLatestImage()
        }
    }

    override fun onCreate() {
        super.onCreate()
        watcherAlive = true
        DebugLog.log(this, "نگهبان روشن شد")
        createChannels()
        startAsForeground()
        lastSeenId = queryLatestImage()?.id ?: -1L
        contentResolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )
        mainHandler.postDelayed(pollRunnable, 2000L)
        restorePendingAutoDeletes()
        // نگهبان واقعاً آماده است؛ درصد روی سوییچ فقط حالا صد می‌شود.
        getSharedPreferences("snapcopy", Context.MODE_PRIVATE).edit()
            .putBoolean("watcher_ready", true).apply()
        // دکمهٔ لبهٔ صفحه هم‌زمان با نگهبان زنده می‌شود؛
        // دکمهٔ لبه فقط توقف موقت و ادامه دارد.
        EdgeHandle.show(this) { paused -> setWatcherPaused(paused) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // «بستن کامل» از اعلان ثابت، نگهبان و دکمهٔ لبه را کامل می‌بندد و
        // انتخاب خاموش بودن را ذخیره می‌کند تا بعد از ری‌استارت هم برنگردد.
        if (intent?.action == ACTION_CLOSE_FULLY) {
            closeWatcherFully()
            return START_NOT_STICKY
        }
        // خاموش و روشن اصلی فقط داخل برنامه است؛ اگر سوییچ برنامه خاموش
        // باشد، سرویس و دکمهٔ لبه نباید از راه دیگری برگردند.
        if (!getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
                .getBoolean("watcher_enabled", true)
        ) {
            stopWatcherFromApp()
            return START_NOT_STICKY
        }
        // اگر دسترسی نمایش تازه داده شده باشد، دکمهٔ لبه همین‌جا برمی‌گردد.
        EdgeHandle.show(this) { paused -> setWatcherPaused(paused) }
        checkLatestImage()
        return START_STICKY
    }

    private fun isWatcherPaused(): Boolean {
        return getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            .getBoolean("watcher_paused", false)
    }

    // توقف موقت از منوی لبه: سرویس، اعلان ثابت و دکمهٔ لبه می‌مانند،
    // فقط شکار اسکرین‌شات انجام نمی‌شود. هنگام ادامه، آخرین عکس دیده‌شده
    // مبنا می‌شود تا اسکرین‌شات‌های زمان توقف بعداً شکار نشوند.
    private fun setWatcherPaused(paused: Boolean) {
        getSharedPreferences("snapcopy", Context.MODE_PRIVATE).edit()
            .putBoolean("watcher_paused", paused)
            .apply()
        if (!paused) {
            lastSeenId = queryLatestImage()?.id ?: lastSeenId
        } else {
            CatchPopup.dismiss(this)
        }
        mainHandler.removeCallbacks(restoreWatcherNotification)
        if (watcherAlive) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_WATCHER, watcherNotification())
        }
        EdgeHandle.syncHandleState(this)
        DebugLog.log(this, if (paused) "نگهبان موقتاً متوقف شد" else "نگهبان ادامه داد")
    }

    private fun stopWatcherFromApp() {
        watcherAlive = false
        mainHandler.removeCallbacks(restoreWatcherNotification)
        mainHandler.removeCallbacks(pollRunnable)
        getSharedPreferences("snapcopy", Context.MODE_PRIVATE).edit()
            .putBoolean("watcher_paused", false)
            .putBoolean("watcher_ready", false)
            .apply()
        EdgeHandle.hide(this)
        CatchPopup.dismiss(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // بستن کامل از اعلان ثابت مثل خاموش کردن اصلی داخل برنامه است:
    // نگهبان خاموش ذخیره می‌شود، سرویس و اعلان ثابت می‌روند و دکمهٔ لبه
    // هم حذف می‌شود. روشن کردن دوباره فقط از سوییچ داخل برنامه است.
    private fun closeWatcherFully() {
        watcherAlive = false
        mainHandler.removeCallbacks(restoreWatcherNotification)
        mainHandler.removeCallbacks(pollRunnable)
        getSharedPreferences("snapcopy", Context.MODE_PRIVATE).edit()
            .putBoolean("watcher_enabled", false)
            .putBoolean("watcher_paused", false)
            .putBoolean("watcher_ready", false)
            .apply()
        EdgeHandle.hide(this)
        CatchPopup.dismiss(this)
        DebugLog.log(this, "نگهبان از اعلان ثابت کامل بسته شد")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        watcherAlive = false
        // زمان‌بندی حذف خودکار این نمونه لغو می‌شود، ولی خود حذف ذخیره شده
        // و با شروع دوبارهٔ نگهبان انجام می‌شود.
        mainHandler.removeCallbacksAndMessages(autoDeleteToken)
        mainHandler.removeCallbacks(restoreWatcherNotification)
        getSharedPreferences("snapcopy", Context.MODE_PRIVATE).edit()
            .putBoolean("watcher_ready", false).apply()
        EdgeHandle.hide(this)
        CatchPopup.dismiss(this)
        mainHandler.removeCallbacks(pollRunnable)
        contentResolver.unregisterContentObserver(observer)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // حالت اصلی اعلان ثابت نگهبان؛ خبر شکار موقتاً روی همین اعلان نوشته
    // می‌شود و بعد دوباره همین حالت برمی‌گردد.
    private fun watcherNotification(): Notification {
        // جمع‌وجور و همیشه دیده می‌شود؛ فقط دو دکمه دارد: باز کردن و بستن کامل.
        // توقف موقت در منوی لبه است و بستن کامل نگهبان و دکمهٔ لبه را می‌بندد.
        val paused = isWatcherPaused()
        return NotificationCompat.Builder(this, CHANNEL_WATCHER)
            .setSmallIcon(R.drawable.ic_stat_snapcopy)
            .setColor(if (paused) 0xFFFACC15.toInt() else 0xFF22C55E.toInt())
            .setContentTitle(if (paused) "● نگهبان متوقفه" else "● نگهبان روشنه")
            .setContentText(if (paused) "شکار نمی‌کنه" else "آماده شکارم")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent())
            .addAction(R.drawable.ic_stat_snapcopy, "باز کردن", openAppIntent())
            .addAction(R.drawable.ic_stat_snapcopy, "بستن کامل", closeFullyIntent())
            .build()
    }

    private fun startAsForeground() {
        val notification = watcherNotification()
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
        if (!watcherAlive) return
        val latest = queryLatestImage()
        if (latest == null) {
            DebugLog.log(this, "آخرین عکس پیدا نشد")
            return
        }
        if (isWatcherPaused()) {
            // در توقف موقت عکس تازه مصرف می‌شود تا بعد از ادامه شکار نشود.
            if (latest.id != lastSeenId && latest.isScreenshot) {
                DebugLog.log(this, "نگهبان متوقفه، اسکرین‌شات شکار نشد")
            }
            lastSeenId = latest.id
            return
        }
        DebugLog.log(
            this,
            "آخرین عکس: id=${latest.id} نام=${latest.name} اسکرین‌شات=${latest.isScreenshot}"
        )
        if (latest.name.contains("com.snapcopy.app")) {
            lastSeenId = latest.id
            DebugLog.log(this, "اسکرین‌شات از خود اسنپ‌کپی بود، شکار نشد")
            return
        }
        if (latest.id == lastSeenId) {
            DebugLog.log(this, "این عکس قبلاً دیده شده، رد شد")
            return
        }
        lastSeenId = latest.id
        val nowSeconds = System.currentTimeMillis() / 1000
        val ageSeconds = nowSeconds - latest.dateAdded
        val isRecent = ageSeconds <= 300
        DebugLog.log(this, "سن عکس: $ageSeconds ثانیه، تازه است=$isRecent")
        if (isRecent && latest.isScreenshot) {
            onScreenshotCaught(latest)
        } else {
            DebugLog.log(this, "شکار نشد: تازه=$isRecent اسکرین‌شات=${latest.isScreenshot}")
        }
    }

    private fun onScreenshotCaught(image: LatestImage) {
        DebugLog.log(this, "اسکرین‌شات شکار شد، خواندن متن شروع شد")
        // خبر شکار همان لحظه می‌رود؛ نتیجهٔ تشخیص بعد از خواندن متن به همان نوتیفیکیشن اضافه می‌شود.
        notifyCaught(image, null)
        readScreenshotText(image)
    }

    // متن اسکرین‌شات روی خود گوشی خوانده می‌شود و مغز تشخیص دنبال کارت، شبا و موبایل می‌گردد.
    private fun readScreenshotText(image: LatestImage) {
        val uri = ContentUris.withAppendedId(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            image.id
        )
        val bitmap = loadBitmap(uri)
        if (bitmap == null) {
            DebugLog.log(this, "عکس خوانده نشد")
            scheduleWatcherRestore(4000L)
            return
        }
        DebugLog.log(this, "عکس خوانده شد: ${bitmap.width}x${bitmap.height}")
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                DebugLog.log(this, "متن خوانده شد: ${result.text.length} حرف")
                DebugLog.log(this, "نمونه متن: " + result.text.take(2000).replace("\n", " | "))
                val digitRuns = Regex("[0-9][0-9\\s\\-]{5,}[0-9]")
                    .findAll(result.text)
                    .map { it.value.filter { ch -> ch.isDigit() } }
                    .filter { it.length >= 9 }
                    .joinToString(" ، ")
                DebugLog.log(this, "رشته‌های عددی: $digitRuns")
                val latinFound = TextBrain.analyzeAll(result.text)
                Thread {
                    val persianText = try {
                        com.snapcopy.app.brain.PersianOcr.read(this, bitmap)
                    } catch (e: Exception) {
                        ""
                    }
                    DebugLog.log(this, "متن فارسی: " + persianText.take(2000).replace("\n", " | "))
                    val headerText = try {
                        com.snapcopy.app.brain.PersianOcr.readHeader(this, bitmap)
                    } catch (e: Exception) {
                        ""
                    }
                    DebugLog.log(this, "متن بالای صفحه: " + headerText.take(500).replace("\n", " | "))
                    val foundList = (latinFound + TextBrain.analyzeAll(persianText))
                        .distinctBy { it.value } +
                        TextBrain.analyzePersian(
                            result.text + "\n" + headerText + "\n" + persianText,
                            sourceAppName(image.name),
                            headerText
                        )
                    mainHandler.post { handleFound(image, foundList) }
                }.start()
            }
            .addOnFailureListener { error ->
                DebugLog.log(this, "خواندن متن خطا داد: ${error.message}")
                scheduleWatcherRestore(4000L)
            }
    }


    private fun handleFound(image: LatestImage, foundList: List<TextBrain.Found>) {
        if (!watcherAlive) {
            // اگر وسط خواندن متن «بستن کامل» زده شده باشد، چیزی ثبت نمی‌شود.
            DebugLog.log(this, "نگهبان کامل بسته شده، نتیجهٔ خواندن متن ثبت نشد")
            return
        }
        if (isWatcherPaused()) {
            // اگر وسط خواندن متن توقف موقت زده شده باشد، نتیجه ثبت نمی‌شود.
            DebugLog.log(this, "نگهبان متوقفه، نتیجهٔ خواندن متن ثبت نشد")
            return
        }
        DebugLog.log(
            this,
            "نتیجه تشخیص: " + if (foundList.isEmpty()) {
                "چیزی پیدا نشد"
            } else {
                foundList.joinToString(" ، ") { it.kind + " " + it.display }
            }
        )
        if (foundList.isNotEmpty()) {
            scheduleAutoDelete(image)
            copyToClipboard(foundList.first())
            notifyCaught(image, foundList.first())
            foundList.forEachIndexed { index, found ->
                val duplicate = saveLastResult(found, image)
                mainHandler.postDelayed(
                    {
                        if (watcherAlive && !isWatcherPaused()) {
                            CatchPopup.show(this, found, duplicate)
                        }
                    },
                    index * 6500L
                )
            }
        } else {
            // چیزی پیدا نشد؛ اعلان ثابت زودتر به حالت نگهبان برمی‌گردد.
            scheduleWatcherRestore(4000L)
        }
    }

    // حذف خودکار پرو: اسکرین‌شات اصلی بعد از مدت انتخاب‌شده از گالری پاک می‌شود.
    // زمان حذف ذخیره می‌شود تا با خاموش شدن گوشی یا بسته شدن سرویس گم نشود؛
    // با شروع دوبارهٔ نگهبان، حذف‌های عقب‌افتاده انجام و بقیه دوباره زمان‌بندی می‌شوند.
    private val autoDeleteToken = Any()

    private fun pendingAutoDeletes(): MutableMap<String, Long> {
        val saved = getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            .getStringSet("pro_autodelete_pending", emptySet()) ?: emptySet()
        val result = mutableMapOf<String, Long>()
        saved.forEach { entry ->
            val parts = entry.split("|", limit = 2)
            val at = parts.getOrNull(0)?.toLongOrNull()
            val uri = parts.getOrNull(1)
            if (at != null && !uri.isNullOrEmpty()) result[uri] = at
        }
        return result
    }

    private fun savePendingAutoDeletes(pending: Map<String, Long>) {
        getSharedPreferences("snapcopy", Context.MODE_PRIVATE).edit()
            .putStringSet(
                "pro_autodelete_pending",
                pending.entries.map { (uri, at) -> "$at|$uri" }.toSet()
            )
            .apply()
    }

    private fun scheduleAutoDelete(image: LatestImage) {
        val prefs = getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("pro_enabled", false)) return
        if (!prefs.getBoolean("pro_autodelete", false)) return
        val now = System.currentTimeMillis()
        // دو حالت: بعد از چند ساعت از شکار، یا در تاریخ و ساعت دلخواه.
        // اگر وقت دلخواه گذشته باشد حذف خودکار خاموش می‌شود تا
        // اسکرین‌شات تازه همان لحظه پاک نشود.
        val deleteAt = if (prefs.getString("pro_autodelete_mode", "delay") == "at") {
            val at = prefs.getLong("pro_autodelete_at", 0L)
            if (at <= now) {
                prefs.edit().putBoolean("pro_autodelete", false).apply()
                return
            }
            at
        } else {
            val hours = prefs.getInt("pro_autodelete_hours", 1).coerceIn(1, 168)
            now + hours * 3600_000L
        }
        val uri = ContentUris.withAppendedId(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, image.id
        ).toString()
        val delay = deleteAt - now
        val pending = pendingAutoDeletes()
        pending[uri] = deleteAt
        savePendingAutoDeletes(pending)
        mainHandler.postDelayed({ runAutoDelete(uri) }, autoDeleteToken, delay)
    }

    private fun restorePendingAutoDeletes() {
        val now = System.currentTimeMillis()
        pendingAutoDeletes().forEach { (uri, at) ->
            val delay = at - now
            if (delay <= 0L) {
                mainHandler.post { runAutoDelete(uri) }
            } else {
                mainHandler.postDelayed({ runAutoDelete(uri) }, autoDeleteToken, delay)
            }
        }
    }

    private fun runAutoDelete(uri: String) {
        val pending = pendingAutoDeletes()
        if (pending.remove(uri) != null) savePendingAutoDeletes(pending)
        // اگر کاربر در این فاصله پرو یا حذف خودکار را خاموش کرده باشد، پاک نمی‌شود.
        val prefs = getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("pro_enabled", false) ||
            !prefs.getBoolean("pro_autodelete", false)
        ) {
            DebugLog.log(this, "حذف خودکار خاموش بود، اسکرین‌شات پاک نشد")
            return
        }
        try {
            val deleted = contentResolver.delete(Uri.parse(uri), null, null)
            if (deleted > 0) {
                DebugLog.log(this, "اسکرین‌شات اصلی خودکار حذف شد")
            } else {
                DebugLog.log(this, "حذف خودکار اسکرین‌شات انجام نشد")
            }
        } catch (e: Exception) {
            DebugLog.log(this, "حذف خودکار اسکرین‌شات نشد")
        }
    }

    // عکس با کیفیت کافی خوانده می‌شود تا عددهای ریز هم دیده شوند، ولی آن‌قدر بزرگ نیست که کند شود.
    private fun loadBitmap(uri: Uri): android.graphics.Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 1440) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun copyToClipboard(found: TextBrain.Found) {
        try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(found.kind, found.copyText))
        } catch (e: Exception) {
            // اگر سیستم کپی در پس‌زمینه را نپذیرفت، دکمهٔ کپی نوتیفیکیشن کار را انجام می‌دهد.
        }
    }

    // رکورد در دیتابیس ثبت می‌شود؛ اگر تکراری باشد دوباره نمی‌رود و تکراری بودنش گفته می‌شود.
    private fun saveLastResult(found: TextBrain.Found, image: LatestImage): Boolean {
        val category = when (found.kind) {
            "شماره کارت", "شماره شبا" -> "شماره کارت"
            "کد رهگیری" -> "کد رهگیری"
            "رسید بانکی" -> "رسید بانکی"
            "چت" -> "چت‌ها"
            "شماره موبایل" -> "شماره موبایل"
            else -> "متفرقه"
        }
        val uri = ContentUris.withAppendedId(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            image.id
        )
        val inserted = com.snapcopy.app.data.RecordsDb(this).insert(
            com.snapcopy.app.data.RecordsDb.Record(
                kind = found.kind,
                value = found.value,
                display = found.display,
                detail = found.detail,
                category = category,
                time = System.currentTimeMillis(),
                imageUri = uri.toString(),
                sourceApp = sourceAppName(image.name)
            )
        )
        if (!inserted) {
            DebugLog.log(this, "تکراری بود، دوباره ثبت نشد: ${found.kind}")
        }
        val lastResult = listOf(found.kind, found.detail)
            .filter { it.isNotBlank() }
            .joinToString(" · ") + "\n" + found.display
        getSharedPreferences("snapcopy", Context.MODE_PRIVATE).edit()
            .putString("last_result", lastResult)
            .putString("last_copy_text", found.copyText)
            .apply()
        EdgeHandle.refresh(this)
        return !inserted
    }

    // اسم برنامهٔ مبدأ از روی اسم فایل اسکرین‌شات فهمیده می‌شود.
    private fun sourceAppName(fileName: String): String {
        return when {
            fileName.contains("org.telegram") -> "تلگرام"
            fileName.contains("com.whatsapp") -> "واتساپ"
            fileName.contains("com.instagram") -> "اینستاگرام"
            fileName.contains("com.google.android.contacts") -> "مخاطب‌ها"
            fileName.contains("com.android.mms") ||
                fileName.contains("messaging") -> "پیامک"
            fileName.contains("bank") -> "همراه‌بانک"
            else -> ""
        }
    }

    // خبر شکار اعلان جدا نمی‌سازد: همان اعلان ثابت نگهبان (همان شناسه و
    // همان کانال) ویرایش می‌شود، دکمهٔ «کپی کن» دارد و بعد از چند ثانیه
    // به حالت اصلی «نگهبان روشنه» برمی‌گردد. شکار تازه، برگشت قبلی را
    // عقب می‌اندازد تا متن تازه زود پاک نشود.
    private fun notifyCaught(image: LatestImage, found: TextBrain.Found?) {
        if (!watcherAlive || isWatcherPaused()) return
        val builder = NotificationCompat.Builder(this, CHANNEL_WATCHER)
            .setSmallIcon(R.drawable.ic_stat_snapcopy)
            .setColor(0xFF22C55E.toInt())
            .setOngoing(true)
            .setOnlyAlertOnce(false)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent())
        if (found != null) {
            val caughtText = listOf(found.display, found.detail)
                .filter { it.isNotBlank() }
            builder
                .setContentTitle("${found.kind} پیدا شد")
                .setContentText(caughtText.joinToString(" · "))
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText(caughtText.joinToString("\n"))
                )
                .addAction(
                    R.drawable.ic_stat_snapcopy,
                    "کپی کن",
                    copyIntent(found)
                )
                .addAction(R.drawable.ic_stat_snapcopy, "باز کردن", openAppIntent())
        } else {
            builder
                .setContentTitle("اسکرین‌شات جدید شکار شد")
                .setContentText(image.name)
                .addAction(R.drawable.ic_stat_snapcopy, "باز کردن", openAppIntent())
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_WATCHER, builder.build())
        // نتیجهٔ تشخیص چند ثانیه می‌ماند تا «کپی کن» زده شود؛ خبر اولیه
        // بیشتر می‌ماند تا نتیجه برسد و جایش را بگیرد.
        scheduleWatcherRestore(if (found != null) 10000L else 15000L)
    }

    private fun copyIntent(found: TextBrain.Found): PendingIntent {
        val intent = Intent(this, CopyActivity::class.java).apply {
            putExtra(CopyActivity.EXTRA_TEXT, found.copyText)
            putExtra(CopyActivity.EXTRA_LABEL, found.kind)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            this,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun closeFullyIntent(): PendingIntent {
        val intent = Intent(this, ScreenshotService::class.java).apply {
            action = ACTION_CLOSE_FULLY
        }
        return PendingIntent.getService(
            this,
            3,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openAppIntent(search: Boolean = false): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (search) putExtra(MainActivity.EXTRA_OPEN_SEARCH, true)
        }
        return PendingIntent.getActivity(
            this,
            if (search) 2 else 0,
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
        // اعلان جدای شکار در نسخهٔ قبلی بود؛ حالا خبر شکار روی همان اعلان
        // ثابت نگهبان می‌نشیند، پس اعلان و کانال قدیمی پاک می‌شوند.
        manager.cancel(NOTIFICATION_CAUGHT)
        manager.deleteNotificationChannel(CHANNEL_CAUGHT)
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
        private const val ACTION_CLOSE_FULLY =
            "com.snapcopy.app.action.CLOSE_WATCHER_FULLY"
    }
}
