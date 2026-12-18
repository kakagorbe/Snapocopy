package com.snapcopy.app.pro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import androidx.core.content.FileProvider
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
    fun prefs(context: Context) =
        context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)

    fun isPro(context: Context): Boolean =
        prefs(context).getBoolean("pro_enabled", false)

    fun setPro(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("pro_enabled", value).apply()
    }
}

// رمزنگاری خزانه با کلید داخل خود گوشی (AndroidKeyStore)؛ کلید از گوشی بیرون نمی‌رود.
object VaultCrypto {
    private const val ALIAS = "snapcopy_vault_key"
    private const val PREFIX = "vault1:"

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

    fun decrypt(text: String): String {
        if (!text.startsWith(PREFIX)) return text
        return try {
            val parts = text.removePrefix(PREFIX).split(":", limit = 2)
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val body = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (e: Exception) {
            "•••"
        }
    }

    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(("snapcopy:" + pin).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object ProEngine {

    fun faDigits(text: String): String {
        val digits = "۰۱۲۳۴۵۶۷۸۹"
        return text.map { ch -> if (ch.isDigit()) digits[ch - '0'] else ch }.joinToString("")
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
    fun cleanShareText(record: RecordsDb.Record): String {
        fun mask(text: String): String =
            Regex("[0-9۰-۹][0-9۰-۹ \\-]{7,}[0-9۰-۹]").replace(text) { match ->
                val raw = match.value
                val digits = raw.filter { it.isDigit() || it in '۰'..'۹' }
                if (digits.length < 10) raw
                else digits.take(4) + " •••• •••• " + digits.takeLast(4)
            }
        return listOf(
            record.kind + if (record.detail.isNotBlank()) " · " + record.detail else "",
            mask(record.display),
            if (record.name.isNotBlank()) record.name else "",
            if (record.note.isNotBlank()) record.note else ""
        ).filter { it.isNotBlank() }.joinToString("\n")
    }

    fun contactText(record: RecordsDb.Record): String {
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
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    // ذخیره در پوشه دانلودها؛ در اندروید قدیمی داخل پوشه خود برنامه.
    fun saveBytes(context: Context, name: String, mime: String, bytes: ByteArray): Uri? {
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
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                uri
            } else {
                val dir = File(context.getExternalFilesDir(null), "exports").apply { mkdirs() }
                val file = File(dir, name)
                file.writeBytes(bytes)
                FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            }
        } catch (e: Exception) {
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
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")

    // فایل اکسل واقعی (xlsx) بدون کتابخانه اضافه ساخته می‌شود.
    fun exportExcel(context: Context, records: List<RecordsDb.Record>): Uri? {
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
        return saveBytes(
            context, "snapcopy-" + stamp() + ".xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            out.toByteArray()
        )
    }

    fun exportPdf(
        context: Context,
        records: List<RecordsDb.Record>,
        title: String = "گزارش اسنپ‌کپی"
    ): Uri? {
        return try {
            val document = PdfDocument()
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
            val lines = mutableListOf<String>()
            records.filter { !it.vault }.forEach { record ->
                lines.add(record.category + " · " + record.kind +
                    if (record.detail.isNotBlank()) " · " + record.detail else "")
                lines.add(record.display)
                if (record.name.isNotBlank() || record.note.isNotBlank()) {
                    lines.add(listOf(record.name, record.note).filter { it.isNotBlank() }
                        .joinToString(" · "))
                }
                lines.add("—")
            }
            if (lines.isEmpty()) lines.add("رکوردی نیست")
            var pageNumber = 1
            var index = 0
            while (index < lines.size) {
                val page = document.startPage(
                    PdfDocument.PageInfo.Builder(595, 842, pageNumber).create()
                )
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                canvas.drawText(title, 545f, 55f, titlePaint)
                var y = 95f
                while (index < lines.size && y < 790f) {
                    val line = lines[index]
                    val chunks = if (line.length <= 70) listOf(line)
                    else line.chunked(70)
                    chunks.forEach { chunk ->
                        if (y < 790f) {
                            canvas.drawText(chunk, 545f, y, paint)
                            y += 22f
                        }
                    }
                    index++
                }
                document.finishPage(page)
                pageNumber++
            }
            val out = ByteArrayOutputStream()
            document.writeTo(out)
            document.close()
            saveBytes(context, "snapcopy-" + stamp() + ".pdf", "application/pdf", out.toByteArray())
        } catch (e: Exception) {
            null
        }
    }

    fun backupJson(context: Context, records: List<RecordsDb.Record>): String {
        val array = JSONArray()
        records.forEach { record ->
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
        }.toString()
    }

    fun saveBackup(context: Context, records: List<RecordsDb.Record>): Uri? =
        saveBytes(
            context, "snapcopy-backup-" + stamp() + ".json", "application/json",
            backupJson(context, records).toByteArray(Charsets.UTF_8)
        )

    fun restoreBackup(context: Context, json: String): Int {
        return try {
            val root = JSONObject(json)
            val array = root.optJSONArray("records") ?: return 0
            val db = RecordsDb(context)
            var added = 0
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val ok = db.insert(
                    RecordsDb.Record(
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
                        vault = item.optBoolean("vault"),
                        reminder = item.optLong("reminder")
                    )
                )
                if (ok) added++
            }
            ProState.prefs(context).edit()
                .putBoolean("pro_autodelete", root.optBoolean("autoDelete"))
                .putInt("pro_autodelete_hours", root.optInt("autoDeleteHours", 1))
                .apply()
            added
        } catch (e: Exception) {
            0
        }
    }

    fun scheduleReminder(context: Context, record: RecordsDb.Record, atMillis: Long) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", record.kind +
                if (record.detail.isNotBlank()) " · " + record.detail else "")
            putExtra("text", record.display)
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
        RecordsDb(context).setReminder(record.value, 0L)
    }

    // محو کردن بخش‌های انتخاب‌شده عکس با پیکسلی کردن؛ boxes نسبت به اندازه عکس‌اند (۰ تا ۱).
    fun redactBitmap(source: Bitmap, boxes: List<RectF>): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val paint = Paint().apply { isFilterBitmap = false }
        boxes.forEach { box ->
            val left = (box.left * result.width).toInt().coerceIn(0, result.width - 1)
            val top = (box.top * result.height).toInt().coerceIn(0, result.height - 1)
            val right = (box.right * result.width).toInt().coerceIn(left + 1, result.width)
            val bottom = (box.bottom * result.height).toInt().coerceIn(top + 1, result.height)
            val w = right - left
            val h = bottom - top
            if (w > 4 && h > 4) {
                val small = Bitmap.createScaledBitmap(
                    Bitmap.createBitmap(result, left, top, w, h),
                    maxOf(1, w / 18), maxOf(1, h / 18), false
                )
                canvas.drawBitmap(
                    small, null,
                    RectF(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()),
                    paint
                )
                // یک لایه تیره هم رویش می‌نشیند تا خواندنش سخت‌تر شود.
                canvas.drawRect(
                    left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(),
                    Paint().apply { color = Color.argb(70, 0, 0, 0) }
                )
            }
        }
        return result
    }

    fun saveBitmap(context: Context, bitmap: Bitmap): Uri? {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        return saveBytes(context, "snapcopy-clean-" + stamp() + ".jpg", "image/jpeg", out.toByteArray())
    }

    // بردن رکورد به خزانه: متن‌های حساس رمز می‌شوند و از لیست اصلی پنهان می‌مانند.
    fun moveToVault(context: Context, record: RecordsDb.Record): Boolean {
        val encrypted = record.copy(
            value = VaultCrypto.encrypt(record.value),
            display = VaultCrypto.encrypt(record.display),
            detail = VaultCrypto.encrypt(record.detail),
            name = VaultCrypto.encrypt(record.name),
            note = VaultCrypto.encrypt(record.note),
            tags = VaultCrypto.encrypt(record.tags),
            vault = true
        )
        return RecordsDb(context).replaceRecord(record.value, encrypted)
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
        val plain = decrypted(record).copy(vault = false)
        return RecordsDb(context).replaceRecord(record.value, plain)
    }
}
