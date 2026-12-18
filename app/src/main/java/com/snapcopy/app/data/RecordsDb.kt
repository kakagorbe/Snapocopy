package com.snapcopy.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// دیتابیس واقعی اسنپ‌کپی روی خود گوشی؛ هیچ داده‌ای جایی ارسال نمی‌شود.
class RecordsDb(context: Context) :
    SQLiteOpenHelper(context, "snapcopy.db", null, 3) {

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
        val note: String = ""
    )

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE records (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "kind TEXT, value TEXT UNIQUE, display TEXT, detail TEXT," +
                "category TEXT, time INTEGER, image_uri TEXT, source_app TEXT, name TEXT, note TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE records ADD COLUMN name TEXT")
            db.execSQL("ALTER TABLE records ADD COLUMN note TEXT")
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
                        note = if (cursor.columnCount > 10) cursor.getString(10) ?: "" else ""
                    )
                )
            }
        }
        return result
    }
}
