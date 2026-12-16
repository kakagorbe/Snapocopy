package com.snapcopy.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast

// صفحهٔ نامرئی کپی: با لمس دکمهٔ کپی در نوتیفیکیشن باز می‌شود،
// متن را در حافظهٔ موقت می‌گذارد و همان لحظه بسته می‌شود.
class CopyActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent.getStringExtra(EXTRA_TEXT)
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "اسنپ‌کپی"
        if (!text.isNullOrEmpty()) {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            Toast.makeText(this, "$label کپی شد", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    companion object {
        const val EXTRA_TEXT = "copy_text"
        const val EXTRA_LABEL = "copy_label"
    }
}
