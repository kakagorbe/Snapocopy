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
    fun read(context: Context, bitmap: Bitmap): String {
        return try {
            val dir = File(context.filesDir, "tesseract")
            val tessdata = File(dir, "tessdata")
            tessdata.mkdirs()
            val dataFile = File(tessdata, "fas.traineddata")
            if (!dataFile.exists() || dataFile.length() == 0L) {
                context.assets.open("tessdata/fas.traineddata").use { input ->
                    dataFile.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val api = TessBaseAPI()
            if (!api.init(dir.absolutePath, "fas")) {
                api.recycle()
                return ""
            }
            ready = true
            api.setImage(bitmap)
            val text = api.utF8Text ?: ""
            api.recycle()
            text
        } catch (e: Exception) {
            ""
        }
    }
}
