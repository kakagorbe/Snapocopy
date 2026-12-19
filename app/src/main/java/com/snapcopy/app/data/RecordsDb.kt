package com.snapcopy.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// دیتابیس واقعی اسنپ‌کپی روی خود گوشی؛ هیچ داده‌ای جایی ارسال نمی‌شود.
class RecordsDb(context: Context) :
    SQLiteOpenHelper(context, "snapcopy.db", null, 5) {

    companion object {
        // سرویس و صفحهٔ اصلی در یک پروسه‌اند؛ تغییر دیتابیس به صفحه خبر داده می‌شود
        // تا شکار تازه بدون خروج و ورود دوباره در لیست دیده شود.
        private val changeListeners = mutableSetOf<() -> Unit>()

        fun addChangeListener(listener: () -> Unit) {
            synchronized(changeListeners) { changeListeners.add(listener) }
        }

        fun removeChangeListener(listener: () -> Unit) {
            synchronized(changeListeners) { changeListeners.remove(listener) }
        }

        private fun notifyChanged() {
            val listeners = synchronized(changeListeners) { changeListeners.toList() }
            listeners.forEach { listener ->
                try {
                    listener()
                } catch (e: Exception) {
                    // خرابی یک شنونده نباید ثبت رکورد را خراب کند.
                }
            }
        }
    }

    data class Record(
        val kind: String,
        val value: String,
        val display: String,
        val detail: String,
        val category: String,
        val time: Long,
        val imageUri: String,
        val sourceApp: String,
        val name: String = "",
        val note: String = "",
        val tags: String = "",
        val vault: Boolean = false,
        val reminder: Long = 0L,
        // وقت حذف اسکرین‌شات همین رکورد از گالری؛ صفر یعنی زمان‌بندی نشده.
        val autoDelete: Long = 0L
    )

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE records (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "kind TEXT, value TEXT UNIQUE, display TEXT, detail TEXT," +
                "category TEXT, time INTEGER, image_uri TEXT, source_app TEXT, name TEXT, note TEXT, tags TEXT, vault INTEGER, reminder INTEGER, auto_delete INTEGER)"
        )
    }

    // ستون فقط وقتی اضافه می‌شود که نباشد؛ اگر اضافه‌کردنش واقعاً خطا بدهد،
    // خطا پنهان نمی‌شود تا نسخهٔ دیتابیس جلو نرود و دفعهٔ بعد دوباره تلاش شود.
    private fun addColumnIfMissing(db: SQLiteDatabase, column: String, type: String) {
        val exists = db.rawQuery("PRAGMA table_info(records)", null).use { cursor ->
            var found = false
            while (cursor.moveToNext()) {
                if (cursor.getString(1) == column) found = true
            }
            found
        }
        if (!exists) {
            db.execSQL("ALTER TABLE records ADD COLUMN $column $type")
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            addColumnIfMissing(db, "name", "TEXT")
            addColumnIfMissing(db, "note", "TEXT")
        }
        if (oldVersion < 4) {
            // فاز هفتم: برچسب، خزانه و یادآور.
            addColumnIfMissing(db, "tags", "TEXT")
            addColumnIfMissing(db, "vault", "INTEGER")
            addColumnIfMissing(db, "reminder", "INTEGER")
        }
        if (oldVersion < 5) {
            // حذف اسکرین‌شات انتخابی هر رکورد از گالری.
            addColumnIfMissing(db, "auto_delete", "INTEGER")
        }
        if (oldVersion < 3) {
            // شماره‌های موبایل قدیمی که در متفرقه بودند به دستهٔ خودشان می‌روند.
            db.execSQL(
                "UPDATE records SET category = 'شماره موبایل' " +
                    "WHERE kind = 'شماره موبایل' AND category = 'متفرقه'"
            )
        }
    }

    // ستون‌های تازه فقط اضافه شده‌اند و ستون‌های قدیمی سر جایشان‌اند؛
    // برگشتن به نسخهٔ قبلی برنامه نباید دیتابیس را خراب یا برنامه را متوقف کند.
    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
    }

    fun delete(value: String) {
        if (writableDatabase.delete("records", "value = ?", arrayOf(value)) > 0) {
            notifyChanged()
        }
    }

    fun updateNameNote(value: String, name: String, note: String) {
        val values = ContentValues().apply {
            put("name", name)
            put("note", note)
        }
        if (writableDatabase.update("records", values, "value = ?", arrayOf(value)) > 0) {
            notifyChanged()
        }
    }

    fun updateTags(value: String, tags: String) {
        val values = ContentValues().apply { put("tags", tags) }
        if (writableDatabase.update("records", values, "value = ?", arrayOf(value)) > 0) {
            notifyChanged()
        }
    }

    fun setReminder(value: String, at: Long) {
        val values = ContentValues().apply { put("reminder", at) }
        if (writableDatabase.update("records", values, "value = ?", arrayOf(value)) > 0) {
            notifyChanged()
        }
    }

    // زمان حذف از گالری برای همهٔ رکوردهای یک اسکرین‌شات یکی است؛
    // چند رکورد ممکن است از یک عکس آمده باشند.
    fun setAutoDeleteForImage(imageUri: String, at: Long) {
        if (imageUri.isBlank()) return
        val values = ContentValues().apply { put("auto_delete", at) }
        if (writableDatabase.update(
                "records", values, "image_uri = ?", arrayOf(imageUri)
            ) > 0
        ) {
            notifyChanged()
        }
    }

    // اسکرین‌شات از گالری پاک شده؛ رکورد می‌ماند ولی عکس کوچک و
    // زمان‌بندی حذفش برداشته می‌شود تا به عکسِ نیست اشاره نکند.
    fun clearImage(imageUri: String) {
        if (imageUri.isBlank()) return
        val values = ContentValues().apply {
            put("image_uri", "")
            put("auto_delete", 0L)
        }
        if (writableDatabase.update(
                "records", values, "image_uri = ?", arrayOf(imageUri)
            ) > 0
        ) {
            notifyChanged()
        }
    }

    // جایگزینی کامل یک رکورد؛ برای بردن به خزانه و برگرداندنش.
    fun replaceRecord(oldValue: String, record: Record): Boolean {
        val values = ContentValues().apply {
            put("kind", record.kind)
            put("value", record.value)
            put("display", record.display)
            put("detail", record.detail)
            put("category", record.category)
            put("time", record.time)
            put("image_uri", record.imageUri)
            put("source_app", record.sourceApp)
            put("name", record.name)
            put("note", record.note)
            put("tags", record.tags)
            put("vault", if (record.vault) 1 else 0)
            put("reminder", record.reminder)
            put("auto_delete", record.autoDelete)
        }
        val ok = try {
            writableDatabase.update("records", values, "value = ?", arrayOf(oldValue)) > 0
        } catch (e: Exception) {
            false
        }
        if (ok) notifyChanged()
        return ok
    }

    // اگر همین شماره قبلاً ثبت شده باشد false برمی‌گردد تا تکراری گفته شود.
    fun insert(record: Record): Boolean {
        val values = ContentValues().apply {
            put("kind", record.kind)
            put("value", record.value)
            put("display", record.display)
            put("detail", record.detail)
            put("category", if (record.kind == "شماره موبایل") "شماره موبایل" else record.category)
            put("time", record.time)
            put("image_uri", record.imageUri)
            put("source_app", record.sourceApp)
            put("name", record.name)
            put("note", record.note)
            put("tags", record.tags)
            put("vault", if (record.vault) 1 else 0)
            put("reminder", record.reminder)
            put("auto_delete", record.autoDelete)
        }
        val id = writableDatabase.insertWithOnConflict(
            "records", null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        val inserted = id != -1L
        if (inserted) notifyChanged()
        return inserted
    }

    fun all(): List<Record> {
        val result = mutableListOf<Record>()
        readableDatabase.query(
            "records", null, null, null, null, null, "time DESC"
        ).use { cursor ->
            // ستون‌ها با اسم خوانده می‌شوند، نه با شماره؛ تا اگر ترتیب ستون‌ها
            // در یک نسخهٔ میانی فرق کرده باشد، مقدارها جابه‌جا خوانده نشوند.
            fun text(column: String): String {
                val index = cursor.getColumnIndex(column)
                return if (index >= 0) cursor.getString(index) ?: "" else ""
            }
            fun number(column: String): Long {
                val index = cursor.getColumnIndex(column)
                return if (index >= 0) cursor.getLong(index) else 0L
            }
            while (cursor.moveToNext()) {
                result.add(
                    Record(
                        kind = text("kind"),
                        value = text("value"),
                        display = text("display"),
                        detail = text("detail"),
                        category = text("category"),
                        time = number("time"),
                        imageUri = text("image_uri"),
                        sourceApp = text("source_app"),
                        name = text("name"),
                        note = text("note"),
                        tags = text("tags"),
                        vault = number("vault") == 1L,
                        reminder = number("reminder"),
                        autoDelete = number("auto_delete")
                    )
                )
            }
        }
        return result
    }
}
