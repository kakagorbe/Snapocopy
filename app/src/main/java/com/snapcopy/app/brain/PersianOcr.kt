package com.snapcopy.app.brain

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File

// خواندن متن فارسی روی خود گوشی با Tesseract؛ دادهٔ زبان داخل برنامه است.
object PersianOcr {

    @Volatile
    private var ready = false

    @Synchronized
    fun readHeader(context: Context, bitmap: Bitmap): String {
        val top = (bitmap.height * 0.035f).toInt()
        val headerHeight = (bitmap.height * 0.085f).toInt().coerceAtLeast(1)
        val left = (bitmap.width * 0.16f).toInt()
        val width = (bitmap.width * 0.62f).toInt().coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(bitmap, left, top, width, headerHeight)
        val scaled = Bitmap.createScaledBitmap(
            cropped, cropped.width * 2, cropped.height * 2, true
        )
        return read(context, scaled)
    }

    @Synchronized
    fun read(context: Context, bitmap: Bitmap): String {
        return try {
            val dir = File(context.filesDir, "tesseract")
            val tessdata = File(dir, "tessdata")
            tessdata.mkdirs()
            listOf("fas", "eng").forEach { lang ->
                val dataFile = File(tessdata, lang + ".traineddata")
                if (!dataFile.exists() || dataFile.length() == 0L) {
                    context.assets.open("tessdata/" + lang + ".traineddata").use { input ->
                        dataFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
            val api = TessBaseAPI()
            if (!api.init(dir.absolutePath, "fas+eng")) {
                api.recycle()
                return ""
            }
            ready = true
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            api.setImage(bitmap)
            val text = api.utF8Text ?: ""
            api.recycle()
            text
        } catch (e: Exception) {
            ""
        }
    }
}
