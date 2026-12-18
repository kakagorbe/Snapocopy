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
        val top = (bitmap.height * 0.04f).toInt()
        val headerHeight = (bitmap.height * 0.045f).toInt().coerceAtLeast(1)
        val left = (bitmap.width * 0.16f).toInt()
        val width = (bitmap.width * 0.62f).toInt().coerceAtLeast(1)
        val cropped = Bitmap.createBitmap(bitmap, left, top, width, headerHeight)
        val scaled = Bitmap.createScaledBitmap(
            cropped, cropped.width * 2, cropped.height * 2, true
        )
        // اسم بالای چت با یک خواندن درمی‌آید؛ سه خواندن فقط وقتی لازم است
        // که خواندن اول تقریباً هیچ حرفی نداده باشد.
        val tessText = readInternal(context, scaled, header = true)
        val paddleText = PaddleOcr.read(context, scaled)
        return listOf(paddleText, tessText).filter { it.isNotBlank() }
            .distinct().joinToString("\n")
    }

    private fun invertIfDark(bitmap: Bitmap): Bitmap {
        val sample = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        var total = 0L
        for (x in 0 until 32) {
            for (y in 0 until 32) {
                val pixel = sample.getPixel(x, y)
                total += android.graphics.Color.red(pixel) +
                    android.graphics.Color.green(pixel) +
                    android.graphics.Color.blue(pixel)
            }
        }
        sample.recycle()
        val average = total / (32 * 32 * 3)
        if (average >= 110) return bitmap
        val inverted = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(inverted)
        val paint = android.graphics.Paint()
        paint.colorFilter = android.graphics.ColorMatrixColorFilter(
            android.graphics.ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return inverted
    }

    @Synchronized
    fun read(context: Context, bitmap: Bitmap): String {
        val tessText = readInternal(context, bitmap, header = false)
        // خواندن هوش مصنوعی فارسی کنار Tesseract؛ عددهای درشت مبلغ را این می‌گیرد.
        // نشانهٔ بین دو متن به مغز تشخیص می‌گوید مبلغ موتور فارسی وزن بیشتری دارد،
        // تا سه خواندن Tesseract با یک مبلغ غلطِ تکراری بر آن غلبه نکنند.
        val paddleText = PaddleOcr.read(context, bitmap)
        return listOf("[[موتور فارسی]]", paddleText, "[[/موتور فارسی]]", tessText)
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun readInternal(context: Context, bitmap: Bitmap, header: Boolean): String {
        return try {
            val dir = File(context.filesDir, "tesseract")
            val tessdata = File(dir, "tessdata")
            tessdata.mkdirs()
            // دادهٔ کامل فارسی حدود ۳٫۳ مگابایت و انگلیسی حدود ۱۵ مگابایت است؛
            // نسخهٔ سبک قدیمی هر دو کوچک‌ترند. آستانه برای هر زبان جدا است تا
            // فایل فارسی در هر خواندن دوباره کپی نشود.
            val minSizes = mapOf("fas" to 1000000L, "eng" to 10000000L)
            minSizes.forEach { (lang, minSize) ->
                val dataFile = File(tessdata, lang + ".traineddata")
                if (!dataFile.exists() || dataFile.length() < minSize) {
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
            val prepared = invertIfDark(bitmap)
            api.setImage(prepared)
            val text = api.utF8Text ?: ""
            // خواندن دوم و سوم فقط برای رسید لازم است که مبلغش رأی‌گیری می‌شود؛
            // چت و کارت و بقیه با همان خواندن اول تمام می‌شوند و سریع می‌مانند.
            val receiptWords = listOf(
                "مبلغ", "تومان", "ریال", "رسید", "بانک",
                "انتقال", "پرداخت", "خرید", "واریز", "تراکنش"
            )
            val needsExtra = if (header) {
                text.count { it.isLetter() } < 2
            } else {
                receiptWords.any { text.contains(it) }
            }
            if (!needsExtra) {
                api.recycle()
                if (prepared !== bitmap) prepared.recycle()
                return text
            }
            // خواندن دوم با عکس بزرگ‌تر و سیاه‌وسفید؛ عددهای فارسیِ مبلغ
            // در خواندن اول گاهی گم می‌شوند، این پاس دوم همان‌ها را می‌گیرد.
            val scaledWidth = (prepared.width * 3) / 2
            val scaledHeight = (prepared.height * 3) / 2
            val scaled = Bitmap.createScaledBitmap(prepared, scaledWidth, scaledHeight, true)
            val gray = Bitmap.createBitmap(scaledWidth, scaledHeight, Bitmap.Config.ARGB_8888)
            val paint = android.graphics.Paint()
            paint.colorFilter = android.graphics.ColorMatrixColorFilter(
                android.graphics.ColorMatrix().apply { setSaturation(0f) }
            )
            android.graphics.Canvas(gray).drawBitmap(scaled, 0f, 0f, paint)
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
            api.setImage(gray)
            val secondText = api.utF8Text ?: ""
            // خواندن سوم سیاه‌وسفید خالص؛ عددهای درشت مبلغ این‌جا جدا می‌شوند.
            val binary = Bitmap.createBitmap(scaledWidth, scaledHeight, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(scaledWidth * scaledHeight)
            gray.getPixels(pixels, 0, scaledWidth, 0, 0, scaledWidth, scaledHeight)
            for (i in pixels.indices) {
                val c = pixels[i]
                val lum = (android.graphics.Color.red(c) * 3 +
                    android.graphics.Color.green(c) * 6 +
                    android.graphics.Color.blue(c)) / 10
                pixels[i] = if (lum > 160) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            }
            binary.setPixels(pixels, 0, scaledWidth, 0, 0, scaledWidth, scaledHeight)
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            api.setImage(binary)
            val thirdText = api.utF8Text ?: ""
            api.recycle()
            scaled.recycle()
            gray.recycle()
            binary.recycle()
            if (prepared !== bitmap) prepared.recycle()
            listOf(text, secondText, thirdText).filter { it.isNotBlank() }.distinct().joinToString("\n")
        } catch (e: Exception) {
            ""
        }
    }
}
