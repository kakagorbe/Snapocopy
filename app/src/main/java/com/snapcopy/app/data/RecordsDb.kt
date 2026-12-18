package com.snapcopy.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// دیتابیس واقعی اسنپ‌کپی روی خود گوشی؛ هیچ داده‌ای جایی ارسال نمی‌شود.
class RecordsDb(context: Context) :
    SQLiteOpenHelper(context, "snapcopy.db", null, 4) {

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
        val reminder: Long = 0L
    )

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE records (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "kind TEXT, value TEXT UNIQUE, display TEXT, detail TEXT," +
                "category TEXT, time INTEGER, image_uri TEXT, source_app TEXT, name TEXT, note TEXT, tags TEXT, vault INTEGER, reminder INTEGER)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE records ADD COLUMN name TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN note TEXT")
        }
        if (oldVersion < 4) {
            // فاز هفتم: برچسب، خزانه و یادآور.
            try { db.execSQL("ALTER TABLE records ADD COLUMN tags TEXT") } catch (e: Exception) {}
            try { db.execSQL("ALTER TABLE records ADD COLUMN vault INTEGER") } catch (e: Exception) {}
            try { db.execSQL("ALTER TABLE records ADD COLUMN reminder INTEGER") } catch (e: Exception) {}
        }
        if (oldVersion < 3) {
            // شماره‌های موبایل قدیمی که در متفرقه بودند به دستهٔ خودشان می‌روند.
            db.execSQL(
                "UPDATE records SET category = 'شماره موبایل' " +
                    "WHERE kind = 'شماره موبایل' AND category = 'متفرقه'"
            )
        }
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
            while (cursor.moveToNext()) {
                result.add(
                    Record(
                        kind = cursor.getString(1) ?: "",
                        value = cursor.getString(2) ?: "",
                        display = cursor.getString(3) ?: "",
                        detail = cursor.getString(4) ?: "",
                        category = cursor.getString(5) ?: "",
                        time = cursor.getLong(6),
                        imageUri = cursor.getString(7) ?: "",
                        sourceApp = cursor.getString(8) ?: "",
                        name = if (cursor.columnCount > 9) cursor.getString(9) ?: "" else "",
                        note = if (cursor.columnCount > 10) cursor.getString(10) ?: "" else "",
                        tags = if (cursor.columnCount > 11) cursor.getString(11) ?: "" else "",
                        vault = cursor.columnCount > 12 && cursor.getInt(12) == 1,
                        reminder = if (cursor.columnCount > 13) cursor.getLong(13) else 0L
                    )
                )
            }
        }
        return result
    }
}
