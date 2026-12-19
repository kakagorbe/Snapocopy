package com.snapcopy.app.pro

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.snapcopy.app.MainActivity
import com.snapcopy.app.R
import com.snapcopy.app.debug.DebugLog
import com.snapcopy.app.data.RecordsDb
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// فاز هفتم: موتور امکانات پرو. همه‌چیز روی خود گوشی انجام می‌شود.
object ProState {
    // اشتراک ماهانه دقیقاً ۳۰ روز است؛ مادام‌العمر تاریخ پایان ندارد.
    const val MONTHLY_DAYS = 30
    const val MONTHLY_PRICE = 49_000L
    const val LIFETIME_PRICE = 199_000L

    // یک ردیف سابقهٔ پرداخت؛ تا فاز هشتم فعال‌سازی آزمایشی است و
    // پرداخت واقعی و مجوز سروری آنجا می‌آید.
    data class Payment(
        val at: Long,
        val title: String,
        val amount: Long
    )

    fun prefs(context: Context) =
        context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)

    fun isPro(context: Context): Boolean {
        val prefs = prefs(context)
        if (!prefs.getBoolean("pro_enabled", false)) return false
        // ماهانه‌ای که وقتش گذشته دیگر فعال نیست؛ فعال‌سازی‌های قدیمی
        // که پلن ذخیره‌شده ندارند مادام‌العمر حساب می‌شوند تا پرویشان نپرد.
        if (prefs.getString("pro_plan", null) == "monthly") {
            val expiresAt = prefs.getLong("pro_expires_at", 0L)
            if (expiresAt in 1..System.currentTimeMillis()) return false
        }
        return true
    }

    // اشتراکی هست یا نه؛ منقضی‌شده هم اشتراک حساب می‌شود تا صفحهٔ
    // مدیریت با هر دو گزینهٔ ماهانه و مادام‌العمر نشانش بدهد.
    fun hasSubscription(context: Context): Boolean =
        prefs(context).getBoolean("pro_enabled", false)

    fun isExpired(context: Context): Boolean {
        val prefs = prefs(context)
        if (!prefs.getBoolean("pro_enabled", false)) return false
        if (prefs.getString("pro_plan", null) != "monthly") return false
        val expiresAt = prefs.getLong("pro_expires_at", 0L)
        return expiresAt in 1..System.currentTimeMillis()
    }

    fun setPro(context: Context, value: Boolean) {
        val editor = prefs(context).edit().putBoolean("pro_enabled", value)
        if (!value) {
            editor.remove("pro_plan")
                .remove("pro_started_at")
                .remove("pro_expires_at")
                .remove("pro_auto_renew")
        }
        editor.apply()
        if (!value) ProEngine.cancelSubscriptionReminder(context)
    }

    private fun recordPayment(context: Context, title: String, amount: Long) {
        val prefs = prefs(context)
        val history = try {
            JSONArray(prefs.getString("pro_history", "[]") ?: "[]")
        } catch (e: Exception) {
            JSONArray()
        }
        history.put(
            JSONObject()
                .put("at", System.currentTimeMillis())
                .put("title", title)
                .put("amount", amount)
        )
        prefs.edit().putString("pro_history", history.toString()).apply()
    }

    fun history(context: Context): List<Payment> {
        val prefs = prefs(context)
        val result = mutableListOf<Payment>()
        try {
            val history = JSONArray(prefs.getString("pro_history", "[]") ?: "[]")
            for (i in 0 until history.length()) {
                val item = history.optJSONObject(i) ?: continue
                result.add(
                    Payment(
                        at = item.optLong("at"),
                        title = item.optString("title"),
                        amount = item.optLong("amount")
                    )
                )
            }
        } catch (e: Exception) {
            // سابقهٔ خراب نباید صفحهٔ مدیریت را ببندد.
        }
        if (result.isEmpty() && hasSubscription(context)) {
            // فعال‌سازی قدیمی سابقه ندارد؛ همان را با تاریخ شروعش نشان بده.
            val lifetime = isLifetime(context)
            result.add(
                Payment(
                    at = startedAt(context),
                    title = if (lifetime) "خرید مادام‌العمر" else "فعال‌سازی ماهانه",
                    amount = if (lifetime) LIFETIME_PRICE else MONTHLY_PRICE
                )
            )
        }
        return result.sortedByDescending { it.at }
    }

    // فعال‌سازی آزمایشی تا فاز هشتم: پلن و تاریخ پایان ذخیره می‌شود تا
    // کارت وضعیت اشتراک ماهانه/مادام‌العمر را درست نشان بدهد.
    fun activate(context: Context, lifetime: Boolean) {
        val now = System.currentTimeMillis()
        prefs(context).edit()
            .putBoolean("pro_enabled", true)
            .putString("pro_plan", if (lifetime) "lifetime" else "monthly")
            .putLong("pro_started_at", now)
            .putLong(
                "pro_expires_at",
                if (lifetime) 0L else now + MONTHLY_DAYS * 24L * 3600_000L
            )
            .putBoolean("pro_auto_renew", !lifetime)
            .apply()
        recordPayment(
            context,
            if (lifetime) "خرید مادام‌العمر" else "فعال‌سازی ماهانه",
            if (lifetime) LIFETIME_PRICE else MONTHLY_PRICE
        )
        ProEngine.scheduleSubscriptionReminder(context)
    }

    // تمدید ماهانه: ۳۰ روز به پایان فعلی اضافه می‌شود؛ اگر منقضی شده
    // باشد از امروز حساب می‌شود تا روزهای سوخته برنگردند.
    fun renewMonthly(context: Context) {
        val now = System.currentTimeMillis()
        val current = expiresAt(context)
        val base = if (current > now) current else now
        val editor = prefs(context).edit()
            .putBoolean("pro_enabled", true)
            .putString("pro_plan", "monthly")
            .putLong("pro_expires_at", base + MONTHLY_DAYS * 24L * 3600_000L)
            .putBoolean("pro_auto_renew", true)
        if (startedAt(context) <= 0L) editor.putLong("pro_started_at", now)
        editor.apply()
        recordPayment(context, "تمدید ماهانه", MONTHLY_PRICE)
        ProEngine.scheduleSubscriptionReminder(context)
    }

    fun upgradeLifetime(context: Context) {
        val now = System.currentTimeMillis()
        val editor = prefs(context).edit()
            .putBoolean("pro_enabled", true)
            .putString("pro_plan", "lifetime")
            .putLong("pro_expires_at", 0L)
            .putBoolean("pro_auto_renew", false)
        if (startedAt(context) <= 0L) editor.putLong("pro_started_at", now)
        editor.apply()
        recordPayment(context, "ارتقا به مادام‌العمر", LIFETIME_PRICE)
        ProEngine.cancelSubscriptionReminder(context)
    }

    // لغو فقط تمدید خودکار را خاموش می‌کند؛ اشتراک تا تاریخ پایانش می‌ماند.
    fun cancelAutoRenew(context: Context) {
        prefs(context).edit().putBoolean("pro_auto_renew", false).apply()
    }

    fun autoRenew(context: Context): Boolean =
        !isLifetime(context) && prefs(context).getBoolean("pro_auto_renew", false)

    fun setAutoRenew(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("pro_auto_renew", value).apply()
    }

    fun reminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean("pro_expiry_reminder", true)

    fun setReminderEnabled(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("pro_expiry_reminder", value).apply()
        if (value) ProEngine.scheduleSubscriptionReminder(context)
        else ProEngine.cancelSubscriptionReminder(context)
    }

    // بازیابی خرید تا فاز هشتم از روی همین گوشی است؛ مجوز سروری آنجا می‌آید.
    // خروجی: "active" فعال برگشت، "expired" اشتراک هست ولی تموم شده،
    // "none" خریدی پیدا نشد.
    fun restorePurchase(context: Context): String = when {
        isPro(context) -> "active"
        isExpired(context) -> "expired"
        else -> "none"
    }

    fun isLifetime(context: Context): Boolean =
        prefs(context).getString("pro_plan", null) != "monthly"

    fun startedAt(context: Context): Long =
        prefs(context).getLong("pro_started_at", 0L)

    fun expiresAt(context: Context): Long =
        prefs(context).getLong("pro_expires_at", 0L)
}

// رمزنگاری خزانه با کلید داخل خود گوشی (AndroidKeyStore)؛ کلید از گوشی بیرون نمی‌رود.
object VaultCrypto {
    private const val ALIAS = "snapcopy_vault_key"
    private const val PREFIX = "vault1:"

    // همزمان‌سازی لازم است: ساخت هم‌زمان کلید می‌تواند کلید قبلی را بازنویسی
    // و داده‌های رمز‌شدهٔ قبلی را برای همیشه ناخوانا کند.
    @Synchronized
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun encrypt(text: String): String {
        if (text.isEmpty()) return text
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val body = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(body, Base64.NO_WRAP)
    }

    // null یعنی متن رمز‌شده خوانده نشد (کلید نیست یا داده خراب است)؛
    // صداکننده نباید در این حالت متن اصلی را با «•••» جایگزین کند.
    fun decryptOrNull(text: String): String? {
        if (!text.startsWith(PREFIX)) return text
        return try {
            val parts = text.removePrefix(PREFIX).split(":", limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val body = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    fun decrypt(text: String): String = decryptOrNull(text) ?: "•••"

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(("snapcopy:" + pin).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object ProEngine {

    fun faDigits(text: String): String {
        val digits = "۰۱۲۳۴۵۶۷۸۹"
        // فقط رقم لاتین تبدیل می‌شود؛ isDigit رقم فارسی را هم می‌گیرد و
        // اندیسش از رشته بیرون می‌زد و برنامه کرش می‌کرد.
        return text.map { ch -> if (ch in '0'..'9') digits[ch - '0'] else ch }.joinToString("")
    }

    fun faNumber(value: Long): String {
        val grouped = String.format(Locale.US, "%,d", value)
        return faDigits(grouped).replace(",", "٬")
    }

    private fun latinDigits(text: String): String = text.map { ch ->
        when (ch) {
            in '۰'..'۹' -> '0' + (ch - '۰')
            in '٠'..'٩' -> '0' + (ch - '٠')
            else -> ch
        }
    }.joinToString("")

    // مبلغ رسید به تومان؛ ریال به تومان تبدیل می‌شود.
    fun amountOf(record: RecordsDb.Record): Long? {
        if (record.category != "رسید بانکی" && record.kind != "رسید بانکی") return null
        val text = latinDigits(record.display + " " + record.value)
        val numbers = Regex("[0-9][0-9,٬ ]*[0-9]|[0-9]+").findAll(text)
            .map { it.value.filter { ch -> ch.isDigit() } }
            .filter { it.length in 3..15 }
            .mapNotNull { it.toLongOrNull() }
            .toList()
        val amount = numbers.maxOrNull() ?: return null
        return if (record.display.contains("ریال")) amount / 10 else amount
    }

    data class Stats(
        val receiptCount: Int,
        val total: Long,
        val average: Long,
        val topBank: String,
        val monthTotal: Long,
        val monthCount: Int,
        val byMonth: List<Pair<String, Long>>
    )

    fun stats(records: List<RecordsDb.Record>): Stats {
        val receipts = records.filter { !it.vault }
            .mapNotNull { record -> amountOf(record)?.let { record to it } }
        val now = Calendar.getInstance()
        val month = receipts.filter { (record, _) ->
            val cal = Calendar.getInstance().apply { timeInMillis = record.time }
            cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                cal.get(Calendar.MONTH) == now.get(Calendar.MONTH)
        }
        val topBank = receipts.groupBy { it.first.detail.ifBlank { "نامشخص" } }
            .maxByOrNull { entry -> entry.value.sumOf { it.second } }?.key ?: "—"
        val byMonth = (5 downTo 0).map { back ->
            val cal = Calendar.getInstance().apply { add(Calendar.MONTH, -back) }
            val label = SimpleDateFormat("MM/yyyy", Locale.US).format(cal.time)
            val sum = receipts.filter { (record, _) ->
                val c = Calendar.getInstance().apply { timeInMillis = record.time }
                c.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
                    c.get(Calendar.MONTH) == cal.get(Calendar.MONTH)
            }.sumOf { it.second }
            faDigits(label) to sum
        }
        val total = receipts.sumOf { it.second }
        return Stats(
            receiptCount = receipts.size,
            total = total,
            average = if (receipts.isEmpty()) 0 else total / receipts.size,
            topBank = topBank,
            monthTotal = month.sumOf { it.second },
            monthCount = month.size,
            byMonth = byMonth
        )
    }

    fun monthlySummary(records: List<RecordsDb.Record>): String {
        val s = stats(records)
        val byCategory = records.filter { !it.vault }
            .groupBy { it.category }
            .entries.sortedByDescending { it.value.size }
            .joinToString("\n") { "• ${it.key}: ${faDigits(it.value.size.toString())} مورد" }
        return "گزارش ماهانه اسنپ‌کپی\n" +
            "رسیدهای این ماه: ${faDigits(s.monthCount.toString())} مورد\n" +
            "جمع خرج این ماه: ${faNumber(s.monthTotal)} تومان\n" +
            "جمع همه رسیدها: ${faNumber(s.total)} تومان\n" +
            "میانگین هر رسید: ${faNumber(s.average)} تومان\n" +
            "بیشترین بانک: ${s.topBank}\n\nدسته‌ها:\n" + byCategory
    }

    data class Folder(
        val title: String,
        val subtitle: String,
        val query: String,
        val category: String,
        val count: Int
    )

    // پوشه‌های هوشمند از روی بانک، شخص، برنامه مبدأ و رسیدهای بزرگ ساخته می‌شوند.
    fun smartFolders(records: List<RecordsDb.Record>): List<Folder> {
        val visible = records.filter { !it.vault }
        val folders = mutableListOf<Folder>()
        visible.filter { it.category == "رسید بانکی" && it.detail.isNotBlank() }
            .groupBy { it.detail }
            .entries.sortedByDescending { it.value.size }
            .take(6)
            .forEach { (bank, items) ->
                folders.add(Folder("رسیدهای $bank", "پوشه هوشمند بانک", bank, "رسید بانکی", items.size))
            }
        visible.filter { it.category == "چت‌ها" && it.detail.isNotBlank() }
            .groupBy { it.detail }
            .entries.sortedByDescending { it.value.size }
            .take(6)
            .forEach { (person, items) ->
                folders.add(Folder("چت با $person", "پوشه هوشمند شخص و گروه", person, "چت‌ها", items.size))
            }
        visible.filter { it.sourceApp.isNotBlank() }
            .groupBy { it.sourceApp }
            .entries.sortedByDescending { it.value.size }
            .take(4)
            .forEach { (app, items) ->
                folders.add(Folder("از $app", "پوشه هوشمند برنامه مبدأ", app, "همه", items.size))
            }
        val big = visible.count { (amountOf(it) ?: 0L) >= 1_000_000L }
        if (big > 0) {
            folders.add(Folder("رسیدهای بزرگ", "یک میلیون تومان به بالا", "", "رسید بانکی", big))
        }
        val tagged = visible.filter { it.tags.isNotBlank() }
        tagged.flatMap { it.tags.split("،", ",").map { tag -> tag.trim() } }
            .filter { it.isNotEmpty() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(6)
            .forEach { (tag, count) ->
                folders.add(Folder("برچسب $tag", "پوشه هوشمند برچسب", tag, "همه", count))
            }
        return folders
    }

    fun onThisDay(records: List<RecordsDb.Record>): List<RecordsDb.Record> {
        val now = Calendar.getInstance()
        return records.filter { record ->
            if (record.vault) return@filter false
            val cal = Calendar.getInstance().apply { timeInMillis = record.time }
            cal.get(Calendar.MONTH) == now.get(Calendar.MONTH) &&
                cal.get(Calendar.DAY_OF_MONTH) == now.get(Calendar.DAY_OF_MONTH) &&
                cal.get(Calendar.YEAR) != now.get(Calendar.YEAR)
        }
    }

    // اشتراک تمیز: شماره‌های بلند وسطشان پوشیده می‌شود.
    fun cleanShareText(input: RecordsDb.Record): String {
        val record = if (input.vault) decrypted(input) else input
        fun mask(text: String): String =
            Regex("[0-9۰-۹٠-٩][0-9۰-۹٠-٩ \\-]{7,}[0-9۰-۹٠-٩]").replace(text) { match ->
                val raw = match.value
                val digits = raw.filter { it.isDigit() }
                if (digits.length < 10) raw
                else digits.take(4) + " •••• •••• " + digits.takeLast(4)
            }
        // همهٔ خط‌ها پوشیده می‌شوند؛ قبلاً شماره داخل عنوان/یادداشت لو می‌رفت.
        return listOf(
            record.kind + if (record.detail.isNotBlank()) " · " + record.detail else "",
            record.display,
            record.name,
            record.note
        ).filter { it.isNotBlank() }.joinToString("\n") { mask(it) }
    }

    fun contactText(input: RecordsDb.Record): String {
        val record = if (input.vault) decrypted(input) else input
        val name = record.name.ifBlank { record.detail }.ifBlank { record.kind }
        val number = if (record.kind == "شماره موبایل") record.value else record.display
        return "$name\n$number"
    }

    fun copyText(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun shareFile(context: Context, uri: Uri, mime: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            // بدون ClipData و مجوز روی خودِ chooser، برنامهٔ گیرنده در
            // بعضی گوشی‌ها به فایل دسترسی پیدا نمی‌کند.
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری").apply {
            clipData = ClipData.newRawUri("", uri)
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK
            )
        })
    }

    // ذخیره در پوشه دانلودها؛ در اندروید قدیمی داخل پوشه خود برنامه.
    fun saveBytes(context: Context, name: String, mime: String, bytes: ByteArray): Uri? {
        var inserted: Uri? = null
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                ) ?: return null
                inserted = uri
                // اگر جریان باز نشود، فایل خالی نباید به‌عنوان خروجی برگردد.
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: run {
                        context.contentResolver.delete(uri, null, null)
                        return null
                    }
                stream.use { it.write(bytes) }
                uri
            } else {
                // حافظهٔ بیرونی ممکن است در دسترس نباشد و null برگردد.
                val base = context.getExternalFilesDir(null) ?: context.filesDir
                val dir = File(base, "exports").apply { mkdirs() }
                val file = File(dir, name)
                file.writeBytes(bytes)
                FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            }
        } catch (e: Exception) {
            // ورودی نیمه‌کارهٔ دانلودها پاک می‌شود تا فایل خالی جا نماند.
            inserted?.let {
                try { context.contentResolver.delete(it, null, null) } catch (ignored: Exception) {}
            }
            null
        }
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(System.currentTimeMillis())

    private fun recordLine(record: RecordsDb.Record): List<String> {
        val date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(record.time)
        return listOf(
            record.category, record.kind, record.detail, record.display,
            record.name, record.note, record.tags, record.sourceApp, date
        )
    }

    private fun xmlEscape(text: String): String = text
        // نویسه‌های کنترلی متن OCR فایل اکسل را خراب می‌کنند؛ حذف می‌شوند.
        .filter { ch ->
            ch == '\t' || ch == '\n' || ch == '\r' ||
                (ch.code >= 0x20 && ch.code != 0xFFFE && ch.code != 0xFFFF)
        }
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")

    // فایل اکسل واقعی (xlsx) بدون کتابخانه اضافه ساخته می‌شود.
    fun exportExcel(context: Context, records: List<RecordsDb.Record>): Uri? {
        return try {
        val header = listOf("دسته", "نوع", "جزئیات", "مقدار", "عنوان", "یادداشت", "برچسب", "برنامه مبدأ", "تاریخ")
        val rows = listOf(header) + records.filter { !it.vault }.map { recordLine(it) }
        val sheet = StringBuilder()
        sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
        rows.forEachIndexed { rowIndex, row ->
            sheet.append("<row r=\"${rowIndex + 1}\">")
            row.forEachIndexed { colIndex, cell ->
                val ref = ('A' + colIndex).toString() + (rowIndex + 1)
                sheet.append(
                    "<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
                        xmlEscape(cell) + "</t></is></c>"
                )
            }
            sheet.append("</row>")
        }
        sheet.append("</sheetData></worksheet>")
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry(
                "[Content_Types].xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                    "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
                    "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>"
            )
            entry(
                "_rels/.rels",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>"
            )
            entry(
                "xl/workbook.xml",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                    "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                    "<sheets><sheet name=\"SnapCopy\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"
            )
            entry(
                "xl/_rels/workbook.xml.rels",
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>"
            )
            entry("xl/worksheets/sheet1.xml", sheet.toString())
        }
        saveBytes(
            context, "snapcopy-" + stamp() + ".xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            out.toByteArray()
        )
        } catch (e: Exception) {
            null
        }
    }

    // عکس رکورد برای PDF با نمونه‌برداری خوانده می‌شود تا اسکرین‌شات بزرگ
    // حافظه را پر نکند؛ اگر عکس از گالری پاک شده باشد، فقط متن می‌آید.
    private fun loadPdfBitmap(context: Context, imageUri: String): Bitmap? {
        return try {
            val uri = Uri.parse(imageUri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1000) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val loaded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return null
            val maxSide = maxOf(loaded.width, loaded.height)
            if (maxSide <= 1000) {
                loaded
            } else {
                val scale = 1000f / maxSide
                Bitmap.createScaledBitmap(
                    loaded,
                    maxOf(1, (loaded.width * scale).toInt()),
                    maxOf(1, (loaded.height * scale).toInt()),
                    true
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    fun exportPdf(
        context: Context,
        records: List<RecordsDb.Record>,
        title: String = "گزارش اسنپ‌کپی",
        includePhotos: Boolean = false
    ): Uri? {
        val document = PdfDocument()
        var page: PdfDocument.Page? = null
        var pageBitmaps = mutableListOf<Bitmap>()
        fun finishPage() {
            page?.let { document.finishPage(it) }
            page = null
            // بیت‌مپ تا تمام شدن صفحه نگه داشته و بعد آزاد می‌شود.
            pageBitmaps.forEach { if (!it.isRecycled) it.recycle() }
            pageBitmaps = mutableListOf()
        }
        return try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(11, 18, 32)
                textSize = 20f
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 12.5f
                textAlign = Paint.Align.RIGHT
            }
            val imagePaint = Paint(
                Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
            )
            // شکستن خط بر اساس پهنای واقعی صفحه؛ برش ۷۰ نویسه‌ای قبلی
            // متن فارسی بلند را از لبهٔ صفحه بیرون می‌انداخت و می‌برید.
            fun wrap(text: String): List<String> {
                val result = mutableListOf<String>()
                text.split("\n").forEach { part ->
                    if (part.isEmpty()) {
                        result.add("")
                        return@forEach
                    }
                    var rest = part
                    while (rest.isNotEmpty()) {
                        if (paint.measureText(rest) <= 495f) {
                            result.add(rest)
                            break
                        }
                        var cut = paint.breakText(rest, true, 495f, null)
                        if (cut <= 0) cut = 1
                        // تا حد ممکن روی فاصله بریده می‌شود تا واژه نصف نشود.
                        val space = rest.lastIndexOf(' ', cut - 1)
                        if (space > cut / 2) cut = space
                        result.add(rest.substring(0, cut).trim())
                        rest = rest.substring(cut).trimStart()
                    }
                }
                return result
            }

            var pageNumber = 1
            var y = 95f
            fun startPage() {
                val newPage = document.startPage(
                    PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                )
                page = newPage
                pageNumber++
                newPage.canvas.drawColor(Color.WHITE)
                newPage.canvas.drawText(title, 545f, 55f, titlePaint)
                y = 95f
            }
            fun ensureSpace(height: Float) {
                if (page == null) startPage()
                if (y + height > 790f) {
                    finishPage()
                    startPage()
                }
            }
            fun drawLine(line: String) {
                ensureSpace(22f)
                page!!.canvas.drawText(line, 545f, y, paint)
                y += 22f
            }

            val visibleRecords = records.filter { !it.vault }
            if (visibleRecords.isEmpty()) drawLine("رکوردی نیست")
            // چند رکورد از یک اسکرین‌شات آمده باشند، عکسش فقط یک بار می‌آید.
            val drawnImageUris = mutableSetOf<String>()
            visibleRecords.forEach { record ->
                wrap(
                    record.category + " · " + record.kind +
                        if (record.detail.isNotBlank()) " · " + record.detail else ""
                ).forEach { drawLine(it) }
                wrap(record.display).forEach { drawLine(it) }
                if (record.name.isNotBlank() || record.note.isNotBlank()) {
                    wrap(
                        listOf(record.name, record.note)
                            .filter { it.isNotBlank() }.joinToString(" · ")
                    ).forEach { drawLine(it) }
                }
                if (includePhotos && record.imageUri.isNotBlank() &&
                    drawnImageUris.add(record.imageUri)
                ) {
                    val bitmap = loadPdfBitmap(context, record.imageUri)
                    if (bitmap != null) {
                        // نسبت واقعی عکس حفظ می‌شود و از قاب صفحه بیرون نمی‌زند.
                        val scale = minOf(
                            495f / bitmap.width,
                            430f / bitmap.height
                        )
                        val width = bitmap.width * scale
                        val height = bitmap.height * scale
                        ensureSpace(height + 18f)
                        val left = (595f - width) / 2f
                        page!!.canvas.drawBitmap(
                            bitmap, null,
                            RectF(left, y, left + width, y + height),
                            imagePaint
                        )
                        pageBitmaps.add(bitmap)
                        y += height + 14f
                    }
                }
                drawLine("—")
            }
            finishPage()
            val out = ByteArrayOutputStream()
            document.writeTo(out)
            saveBytes(context, "snapcopy-" + stamp() + ".pdf", "application/pdf", out.toByteArray())
        } catch (e: Exception) {
            null
        } finally {
            // اگر وسط کار خطا شد، صفحهٔ باز هم بسته می‌شود تا سند خراب نماند.
            try { finishPage() } catch (ignored: Exception) {}
            document.close()
        }
    }

    fun backupJson(context: Context, records: List<RecordsDb.Record>): String {
        val array = JSONArray()
        records.forEach { input ->
            // کلید خزانه از گوشی بیرون نمی‌رود؛ اگر متن رمز‌شده در پشتیبان
            // بماند، روی گوشی دیگر (یا بعد از نصب دوباره) برای همیشه
            // ناخوانا می‌شود. پس رکورد خزانه در فایل پشتیبان خوانا نوشته
            // و هنگام برگرداندن دوباره رمز می‌شود. خودِ فایل پشتیبان
            // حساس است و نباید دست کسی بیفتد.
            val record = if (input.vault) decrypted(input) else input
            array.put(JSONObject().apply {
                put("kind", record.kind)
                put("value", record.value)
                put("display", record.display)
                put("detail", record.detail)
                put("category", record.category)
                put("time", record.time)
                put("imageUri", record.imageUri)
                put("sourceApp", record.sourceApp)
                put("name", record.name)
                put("note", record.note)
                put("tags", record.tags)
                put("vault", record.vault)
                put("reminder", record.reminder)
                put("autoDelete", record.autoDelete)
            })
        }
        val prefs = ProState.prefs(context)
        return JSONObject().apply {
            put("app", "snapcopy")
            put("version", 1)
            put("records", array)
            put("pro", prefs.getBoolean("pro_enabled", false))
            put("autoDelete", prefs.getBoolean("pro_autodelete", false))
            put("autoDeleteHours", prefs.getInt("pro_autodelete_hours", 1))
            put("autoDeleteMode", prefs.getString("pro_autodelete_mode", "delay"))
            put("autoDeleteAt", prefs.getLong("pro_autodelete_at", 0L))
        }.toString()
    }

    fun saveBackup(context: Context, records: List<RecordsDb.Record>): Uri? =
        saveBytes(
            context, "snapcopy-backup-" + stamp() + ".json", "application/json",
            backupJson(context, records).toByteArray(Charsets.UTF_8)
        )

    fun restoreBackup(context: Context, json: String): Int {
        var added = 0
        try {
            val root = JSONObject(json)
            val array = root.optJSONArray("records") ?: return 0
            val db = RecordsDb(context)
            // رکورد خزانه هر بار با رمز تازه برمی‌گردد و تکراری‌بودنش از
            // روی مقدار رمز‌شده فهمیده نمی‌شود؛ با مقدار خوانا سنجیده می‌شود
            // تا برگرداندن دوبارهٔ یک پشتیبان، خزانه را دو برابر نکند.
            val existing = db.all().map {
                if (it.vault) decrypted(it).value else it.value
            }.toMutableSet()
            for (i in 0 until array.length()) {
                // یک رکورد خراب نباید برگرداندن بقیه را متوقف کند.
                val item = array.optJSONObject(i) ?: continue
                val vault = item.optBoolean("vault")
                var record = RecordsDb.Record(
                    kind = item.optString("kind"),
                    value = item.optString("value"),
                    display = item.optString("display"),
                    detail = item.optString("detail"),
                    category = item.optString("category"),
                    time = item.optLong("time"),
                    imageUri = item.optString("imageUri"),
                    sourceApp = item.optString("sourceApp"),
                    name = item.optString("name"),
                    note = item.optString("note"),
                    tags = item.optString("tags"),
                    vault = vault,
                    reminder = item.optLong("reminder"),
                    autoDelete = item.optLong("autoDelete")
                )
                if (record.value.isBlank() || record.kind.isBlank()) continue
                if (record.value in existing) continue
                val plainValue = record.value
                if (vault && !record.value.startsWith("vault1:")) {
                    // پشتیبان تازه خواناست؛ دوباره با کلید همین گوشی رمز می‌شود.
                    // پشتیبان قدیمیِ رمز‌شده همان‌طور می‌ماند تا روی همان
                    // گوشی قبلی هنوز خوانا باشد.
                    record = try {
                        record.copy(
                            value = VaultCrypto.encrypt(record.value),
                            display = VaultCrypto.encrypt(record.display),
                            detail = VaultCrypto.encrypt(record.detail),
                            name = VaultCrypto.encrypt(record.name),
                            note = VaultCrypto.encrypt(record.note),
                            tags = VaultCrypto.encrypt(record.tags),
                            reminder = 0L
                        )
                    } catch (e: Exception) {
                        continue
                    }
                }
                if (db.insert(record)) {
                    added++
                    existing.add(plainValue)
                    // یادآور آینده دوباره گذاشته می‌شود؛ قبلاً فقط عددش
                    // در دیتابیس می‌ماند و هیچ‌وقت زنگ نمی‌خورد.
                    if (!vault && record.reminder > System.currentTimeMillis()) {
                        scheduleReminder(context, record, record.reminder)
                    }
                    // حذف زمان‌بندی‌شدهٔ اسکرین‌شات این رکورد هم دوباره گذاشته می‌شود.
                    if (record.autoDelete > System.currentTimeMillis()) {
                        scheduleRecordAutoDelete(context, record, record.autoDelete)
                    }
                }
            }
            // فقط اگر پشتیبان این تنظیم را دارد بازنویسی می‌شود.
            val editor = ProState.prefs(context).edit()
            if (root.has("autoDelete")) {
                editor.putBoolean("pro_autodelete", root.optBoolean("autoDelete"))
            }
            if (root.has("autoDeleteHours")) {
                editor.putInt(
                    "pro_autodelete_hours",
                    root.optInt("autoDeleteHours", 1).coerceIn(1, 168)
                )
            }
            if (root.has("autoDeleteMode")) {
                editor.putString(
                    "pro_autodelete_mode",
                    if (root.optString("autoDeleteMode") == "at") "at" else "delay"
                )
            }
            if (root.has("autoDeleteAt")) {
                editor.putLong("pro_autodelete_at", root.optLong("autoDeleteAt", 0L))
            }
            editor.apply()
            // تنظیم حذف کلیِ برگشته هم واقعاً در صف می‌رود؛ در حالت
            // تاریخ دلخواه عکس‌های رکوردهای برگشته هم شاملش می‌شوند.
            val restoredPrefs = ProState.prefs(context)
            val restoredAt = restoredPrefs.getLong("pro_autodelete_at", 0L)
            if (restoredPrefs.getBoolean("pro_autodelete", false) &&
                restoredPrefs.getString("pro_autodelete_mode", "delay") == "at" &&
                restoredAt > System.currentTimeMillis()
            ) {
                enqueueExistingForGlobalAutoDelete(context, restoredAt)
            } else {
                restoreGlobalAutoDeletes(context)
            }
        } catch (e: Exception) {
            // تعداد واقعیِ برگشته گزارش می‌شود، نه صفرِ دروغین.
        }
        return added
    }

    fun scheduleReminder(context: Context, record: RecordsDb.Record, atMillis: Long) {
        // وقت گذشته یادآور نمی‌شود؛ وگرنه اعلان همان لحظه می‌آمد.
        if (atMillis <= System.currentTimeMillis()) return
        val plain = if (record.vault) decrypted(record) else record
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", plain.kind +
                if (plain.detail.isNotBlank()) " · " + plain.detail else "")
            putExtra("text", plain.display)
            // شناسهٔ ثابت اعلان، تا یادآورها روی هم نیفتند و همدیگر را پاک نکنند.
            putExtra("id", record.value.hashCode())
            putExtra("value", record.value)
        }
        val pending = PendingIntent.getBroadcast(
            context, record.value.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        } catch (e: Exception) {
            alarm.set(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
        RecordsDb(context).setReminder(record.value, atMillis)
    }

    fun cancelReminder(context: Context, record: RecordsDb.Record) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, record.value.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pending)
        pending.cancel()
        RecordsDb(context).setReminder(record.value, 0L)
    }


    // یادآوری قبل از پایان اشتراک ماهانه: سه روز مانده به پایان خبر
    // می‌دهد؛ اگر کمتر از سه روز مانده باشد همان لحظهٔ روشن‌کردن می‌آید.
    private const val SUBSCRIPTION_REMINDER_ID = 987001

    fun scheduleSubscriptionReminder(context: Context) {
        cancelSubscriptionReminder(context)
        if (!ProState.reminderEnabled(context)) return
        if (ProState.isLifetime(context) || ProState.isExpired(context)) return
        val expiresAt = ProState.expiresAt(context)
        if (expiresAt <= System.currentTimeMillis()) return
        var at = expiresAt - 3L * 24L * 3600_000L
        if (at <= System.currentTimeMillis()) at = System.currentTimeMillis() + 5000L
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", "اشتراک پرو رو به پایانه ◆")
            putExtra(
                "text",
                "اشتراک ماهانه‌ت به‌زودی تموم می‌شه؛ تمدیدش کن یا مادام‌العمرش کن."
            )
            putExtra("id", SUBSCRIPTION_REMINDER_ID)
        }
        val pending = PendingIntent.getBroadcast(
            context, SUBSCRIPTION_REMINDER_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } catch (e: Exception) {
            alarm.set(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    fun cancelSubscriptionReminder(context: Context) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, SUBSCRIPTION_REMINDER_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pending)
        pending.cancel()
    }

    // زنگ یادآورها با خاموش شدن گوشی از بین می‌رود؛ بعد از روشن شدن،
    // آینده‌ها دوباره گذاشته می‌شوند و عقب‌افتاده‌ها کمی بعد خبر می‌دهند
    // تا پنل «یادآور فعاله» نگوید ولی اعلانی نیاید.
    fun restoreReminders(context: Context) {
        val now = System.currentTimeMillis()
        RecordsDb(context).all()
            .filter { it.reminder > 0L }
            .forEach { record ->
                if (record.vault) {
                    // یادآور رکورد خزانه نباید متن خوانا را در اعلان نشان بدهد.
                    RecordsDb(context).setReminder(record.value, 0L)
                } else {
                    val at = if (record.reminder > now) record.reminder else now + 5000L
                    scheduleReminder(context, record, at)
                }
            }
    }

    // حذف خودکار کلیِ کشوی تنظیمات: وقت حذف هر عکس ذخیره می‌شود و یک
    // زنگ برای نزدیک‌ترین وقت گذاشته می‌شود؛ پس به زنده ماندن نگهبان
    // یا روشن ماندن گوشی وابسته نیست و بعد از ری‌استارت هم برمی‌گردد.
    private fun globalAutoDeletePending(context: Context): MutableMap<String, Long> {
        val saved = ProState.prefs(context)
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

    private fun saveGlobalAutoDeletePending(context: Context, pending: Map<String, Long>) {
        ProState.prefs(context).edit()
            .putStringSet(
                "pro_autodelete_pending",
                pending.entries.map { (uri, at) -> "$at|$uri" }.toSet()
            )
            .apply()
    }

    private fun globalAutoDeleteAlarmPending(context: Context): PendingIntent {
        val intent = Intent(context, AutoDeleteReceiver::class.java).apply {
            data = Uri.parse("snapcopy://global-autodelete")
            putExtra("globalBatch", true)
        }
        return PendingIntent.getBroadcast(
            context, 0x5A17, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleGlobalAutoDeleteAlarm(context: Context) {
        val pending = globalAutoDeletePending(context)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val alarmPending = globalAutoDeleteAlarmPending(context)
        val nextAt = pending.values.minOrNull()
        if (nextAt == null) {
            alarm.cancel(alarmPending)
            return
        }
        val at = maxOf(nextAt, System.currentTimeMillis() + 1000L)
        try {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmPending)
        } catch (e: Exception) {
            alarm.set(AlarmManager.RTC_WAKEUP, at, alarmPending)
        }
    }

    fun scheduleGlobalAutoDelete(context: Context, imageUri: String, atMillis: Long) {
        if (imageUri.isBlank() || atMillis <= System.currentTimeMillis()) return
        val pending = globalAutoDeletePending(context)
        pending[imageUri] = atMillis
        saveGlobalAutoDeletePending(context, pending)
        scheduleGlobalAutoDeleteAlarm(context)
    }

    // حالت تاریخ دلخواه کشو: عکس‌های رکوردهای قبلی هم تا آن وقت گرفته
    // شده‌اند، پس همه‌شان همان وقت در صف حذف می‌روند، نه فقط شکارهای بعدی.
    fun enqueueExistingForGlobalAutoDelete(context: Context, atMillis: Long) {
        if (atMillis <= System.currentTimeMillis()) return
        val pending = globalAutoDeletePending(context)
        RecordsDb(context).all()
            .map { it.imageUri }
            .filter { it.isNotBlank() }
            .distinct()
            .forEach { pending[it] = atMillis }
        // وقت قبلیِ عکس‌های در صف هم به وقت تازه منتقل می‌شود.
        pending.keys.toList().forEach { pending[it] = atMillis }
        saveGlobalAutoDeletePending(context, pending)
        scheduleGlobalAutoDeleteAlarm(context)
    }

    fun cancelGlobalAutoDeletes(context: Context) {
        saveGlobalAutoDeletePending(context, emptyMap())
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(globalAutoDeleteAlarmPending(context))
    }

    fun restoreGlobalAutoDeletes(context: Context) {
        val prefs = ProState.prefs(context)
        if (!ProState.isPro(context) ||
            !prefs.getBoolean("pro_autodelete", false)
        ) {
            cancelGlobalAutoDeletes(context)
            return
        }
        scheduleGlobalAutoDeleteAlarm(context)
    }

    // سر وقت حذف کلی: هر عکس جدا تلاش می‌شود. اندرویدهای تازه برای عکس
    // برنامه‌های دیگر تأیید کاربر می‌خواهند؛ در آن حالت شکست بی‌صدا
    // نمی‌ماند و یک اعلان جمعی می‌آید تا داخل برنامه تأیید شود.
    fun processDueGlobalAutoDeletes(context: Context) {
        val prefs = ProState.prefs(context)
        if (!ProState.isPro(context) ||
            !prefs.getBoolean("pro_autodelete", false)
        ) {
            cancelGlobalAutoDeletes(context)
            return
        }
        val now = System.currentTimeMillis()
        val pending = globalAutoDeletePending(context)
        val due = pending.filterValues { it <= now }
        if (due.isEmpty()) {
            scheduleGlobalAutoDeleteAlarm(context)
            return
        }
        due.keys.forEach { pending.remove(it) }
        saveGlobalAutoDeletePending(context, pending)
        var needsConsent = 0
        due.keys.forEach { imageUri ->
            val deleted = try {
                context.contentResolver.delete(Uri.parse(imageUri), null, null)
            } catch (e: Exception) {
                -1
            }
            if (deleted > 0) {
                RecordsDb(context).clearImage(imageUri)
            } else {
                val stillThere = try {
                    context.contentResolver.openInputStream(Uri.parse(imageUri))
                        ?.use { true } ?: false
                } catch (e: Exception) {
                    false
                }
                if (!stillThere) {
                    RecordsDb(context).clearImage(imageUri)
                } else {
                    needsConsent++
                }
            }
        }
        if (needsConsent > 0) {
            DebugLog.log(context, "حذف خودکار کلی تأیید کاربر می‌خواهد")
            notifyGlobalAutoDeleteNeedsConsent(context, needsConsent)
        } else {
            DebugLog.log(context, "اسکرین‌شات‌های حذف خودکار کلی از گالری پاک شدند")
        }
        // اگر وقت دلخواه گذشته، حذف خودکار خاموش می‌شود تا شکار تازه
        // همان لحظه پاک نشود؛ حالت چندساعته برای شکارهای بعدی روشن می‌ماند.
        if (prefs.getString("pro_autodelete_mode", "delay") == "at" &&
            prefs.getLong("pro_autodelete_at", 0L) <= now
        ) {
            prefs.edit().putBoolean("pro_autodelete", false).apply()
            cancelGlobalAutoDeletes(context)
        } else {
            scheduleGlobalAutoDeleteAlarm(context)
        }
    }

    private fun notifyGlobalAutoDeleteNeedsConsent(context: Context, count: Int) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    "autodelete", "حذف از گالری", NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val open = PendingIntent.getActivity(
            context, 0x5A18,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = "وقت حذف خودکار " + faDigits(count.toString()) +
            " اسکرین‌شات رسیده، ولی گوشی برای پاک کردنشون تأییدت رو می‌خواد؛ " +
            "تو اسنپ‌کپی روی رکوردشون «حذف از گالری» رو بزن و تأیید کن. رکوردها می‌مونن."
        val notification = NotificationCompat.Builder(context, "autodelete")
            .setSmallIcon(R.drawable.ic_stat_snapcopy)
            .setContentTitle("🧹 حذف خودکار")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(0x5A18, notification)
    }

    // حذف انتخابی اسکرین‌شات یک رکورد از گالری؛ خود رکورد در برنامه می‌ماند.
    // واحد زمان‌بندی خودِ عکس است، چون چند رکورد می‌توانند از یک اسکرین‌شات باشند.
    // این انتخاب جدا از حذف خودکار کلیِ تنظیمات است و با خاموش بودن آن هم انجام می‌شود.
    private fun recordAutoDeletePending(
        context: Context,
        imageUri: String
    ): PendingIntent {
        val intent = Intent(context, AutoDeleteReceiver::class.java).apply {
            // شناسه از روی نشانی عکس است، نه متن رکورد؛ چیزی حساس در آن نیست.
            data = Uri.parse("snapcopy://autodelete/" + imageUri.hashCode())
            putExtra("imageUri", imageUri)
        }
        return PendingIntent.getBroadcast(
            context, imageUri.hashCode() xor 0x5A17, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun scheduleRecordAutoDelete(
        context: Context,
        record: RecordsDb.Record,
        atMillis: Long
    ): Boolean {
        if (record.imageUri.isBlank()) return false
        if (atMillis <= System.currentTimeMillis()) return false
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = recordAutoDeletePending(context, record.imageUri)
        try {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        } catch (e: Exception) {
            alarm.set(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
        RecordsDb(context).setAutoDeleteForImage(record.imageUri, atMillis)
        return true
    }

    fun cancelRecordAutoDelete(context: Context, record: RecordsDb.Record) {
        cancelRecordAutoDelete(context, record.imageUri)
    }

    fun cancelRecordAutoDelete(context: Context, imageUri: String) {
        if (imageUri.isBlank()) return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = recordAutoDeletePending(context, imageUri)
        alarm.cancel(pending)
        pending.cancel()
        RecordsDb(context).setAutoDeleteForImage(imageUri, 0L)
    }

    // بعد از روشن شدن گوشی زنگ‌های حذف از بین می‌روند؛ آینده‌ها دوباره
    // گذاشته می‌شوند و عقب‌افتاده‌ها کمی بعد اجرا می‌شوند.
    fun restoreRecordAutoDeletes(context: Context) {
        val now = System.currentTimeMillis()
        RecordsDb(context).all()
            .filter { it.imageUri.isNotBlank() && it.autoDelete > 0L }
            .distinctBy { it.imageUri }
            .forEach { record ->
                val at = if (record.autoDelete > now) record.autoDelete else now + 5000L
                val alarm =
                    context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val pending = recordAutoDeletePending(context, record.imageUri)
                try {
                    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
                } catch (e: Exception) {
                    alarm.set(AlarmManager.RTC_WAKEUP, at, pending)
                }
            }
    }

    // محو کردن بخش‌های انتخاب‌شده عکس با پیکسلی کردن؛ boxes نسبت به اندازه عکس‌اند (۰ تا ۱).
    fun redactBitmap(source: Bitmap, boxes: List<RectF>): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val paint = Paint().apply { isFilterBitmap = false }
        boxes.forEach { box ->
            // کادر وارونه (کشیدن از راست به چپ یا پایین به بالا) هم درست می‌شود.
            val left = (minOf(box.left, box.right) * result.width).toInt()
                .coerceIn(0, result.width - 1)
            val top = (minOf(box.top, box.bottom) * result.height).toInt()
                .coerceIn(0, result.height - 1)
            val right = (maxOf(box.left, box.right) * result.width).toInt()
                .coerceIn(left + 1, result.width)
            val bottom = (maxOf(box.top, box.bottom) * result.height).toInt()
                .coerceIn(top + 1, result.height)
            val w = right - left
            val h = bottom - top
            if (w > 4 && h > 4) {
                val cropped = Bitmap.createBitmap(result, left, top, w, h)
                val small = Bitmap.createScaledBitmap(
                    cropped, maxOf(1, w / 18), maxOf(1, h / 18), false
                )
                canvas.drawBitmap(
                    small, null,
                    RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
                    paint
                )
                if (small !== cropped) small.recycle()
                cropped.recycle()
                // یک لایه تیره هم رویش می‌نشیند تا خواندنش سخت‌تر شود.
                canvas.drawRect(
                    left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(),
                    Paint().apply { color = Color.argb(70, 0, 0, 0) }
                )
            } else {
                // کادر خیلی کوچک قبلاً اصلاً محو نمی‌شد و خوانا می‌ماند.
                canvas.drawRect(
                    left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(),
                    Paint().apply { color = Color.BLACK }
                )
            }
        }
        return result
    }

    fun saveBitmap(context: Context, bitmap: Bitmap): Uri? {
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)) return null
        return saveBytes(context, "snapcopy-clean-" + stamp() + ".jpg", "image/jpeg", out.toByteArray())
    }

    // بردن رکورد به خزانه: متن‌های حساس رمز می‌شوند و از لیست اصلی پنهان می‌مانند.
    fun moveToVault(context: Context, record: RecordsDb.Record): Boolean {
        // رکورد خزانه دوباره رمز نمی‌شود؛ وگرنه با یک بار باز کردن،
        // متن هنوز رمز‌شده می‌ماند و رکورد خراب می‌شود.
        if (record.vault) return false
        val encrypted = try {
            record.copy(
                value = VaultCrypto.encrypt(record.value),
                display = VaultCrypto.encrypt(record.display),
                detail = VaultCrypto.encrypt(record.detail),
                name = VaultCrypto.encrypt(record.name),
                note = VaultCrypto.encrypt(record.note),
                tags = VaultCrypto.encrypt(record.tags),
                vault = true,
                // یادآور رکورد خزانه نباید متن خوانا را در اعلان نشان بدهد.
                reminder = 0L
            )
        } catch (e: Exception) {
            return false
        }
        val ok = RecordsDb(context).replaceRecord(record.value, encrypted)
        if (ok && record.reminder > 0L) cancelReminder(context, record)
        return ok
    }

    fun decrypted(record: RecordsDb.Record): RecordsDb.Record = record.copy(
        value = VaultCrypto.decrypt(record.value),
        display = VaultCrypto.decrypt(record.display),
        detail = VaultCrypto.decrypt(record.detail),
        name = VaultCrypto.decrypt(record.name),
        note = VaultCrypto.decrypt(record.note),
        tags = VaultCrypto.decrypt(record.tags)
    )

    fun removeFromVault(context: Context, record: RecordsDb.Record): Boolean {
        // اگر کلید نباشد یا متن خراب باشد، رکورد رمز‌شده دست‌نخورده
        // می‌ماند؛ قبلاً با «•••» جایگزین و برای همیشه نابود می‌شد.
        val value = VaultCrypto.decryptOrNull(record.value) ?: return false
        val display = VaultCrypto.decryptOrNull(record.display) ?: return false
        val detail = VaultCrypto.decryptOrNull(record.detail) ?: return false
        val name = VaultCrypto.decryptOrNull(record.name) ?: return false
        val note = VaultCrypto.decryptOrNull(record.note) ?: return false
        val tags = VaultCrypto.decryptOrNull(record.tags) ?: return false
        val plain = record.copy(
            value = value, display = display, detail = detail,
            name = name, note = note, tags = tags, vault = false
        )
        return RecordsDb(context).replaceRecord(record.value, plain)
    }
}
