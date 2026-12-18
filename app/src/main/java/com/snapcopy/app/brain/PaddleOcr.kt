package com.snapcopy.app.brain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// خواندن فارسی با موتور هوش مصنوعی PaddleOCR (مدل عربی PP-OCRv5) روی خود گوشی.
// مدل‌ها هنگام بیلد دانلود و داخل برنامه گذاشته می‌شوند؛ موقع استفاده اینترنت لازم نیست.
// این خواندن کنار Tesseract می‌نشیند و متنش به همان مغز تشخیص می‌رسد.
object PaddleOcr {

    private var env: OrtEnvironment? = null
    private var detSession: OrtSession? = null
    private var recSession: OrtSession? = null
    private var dict: List<String> = emptyList()
    private var initFailed = false

    private data class Box(var left: Int, var top: Int, var right: Int, var bottom: Int) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
    }

    @Synchronized
    fun read(context: Context, bitmap: Bitmap): String {
        return try {
            if (!ensureInit(context)) return ""
            val boxes = detect(bitmap)
            boxes.mapNotNull { recognize(bitmap, it) }
                .filter { it.isNotBlank() }
                .joinToString("\n")
        } catch (e: Exception) {
            ""
        }
    }

    private fun ensureInit(context: Context): Boolean {
        if (detSession != null && recSession != null) return true
        if (initFailed) return false
        return try {
            val environment = OrtEnvironment.getEnvironment()
            val options = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(2)
            }
            val detBytes = context.assets.open("paddle/det.onnx").use { it.readBytes() }
            val recBytes = context.assets.open("paddle/rec.onnx").use { it.readBytes() }
            dict = context.assets.open("paddle/dict.txt").bufferedReader(Charsets.UTF_8)
                .use { reader -> reader.readLines() }
            env = environment
            detSession = environment.createSession(detBytes, options)
            recSession = environment.createSession(recBytes, options)
            true
        } catch (e: Exception) {
            initFailed = true
            false
        }
    }

    // پیدا کردن جای خط‌های متن با مدل تشخیص؛ خروجی نقشهٔ احتمال متن است.
    private fun detect(bitmap: Bitmap): List<Box> {
        val session = detSession ?: return emptyList()
        val environment = env ?: return emptyList()
        val maxSide = 1280f
        val scale = min(1f, maxSide / max(bitmap.width, bitmap.height))
        val dw = max(32, (bitmap.width * scale / 32f).roundToInt() * 32)
        val dh = max(32, (bitmap.height * scale / 32f).roundToInt() * 32)
        val resized = Bitmap.createScaledBitmap(bitmap, dw, dh, true)
        val pixels = IntArray(dw * dh)
        resized.getPixels(pixels, 0, dw, 0, 0, dw, dh)
        if (resized !== bitmap) resized.recycle()
        // مدل Paddle رنگ‌ها را BGR و با میانگین و انحراف ImageNet می‌خواهد.
        val mean = floatArrayOf(0.485f, 0.456f, 0.406f)
        val std = floatArrayOf(0.229f, 0.224f, 0.225f)
        val plane = dw * dh
        val data = FloatArray(3 * plane)
        for (i in pixels.indices) {
            val c = pixels[i]
            data[i] = (Color.blue(c) / 255f - mean[0]) / std[0]
            data[plane + i] = (Color.green(c) / 255f - mean[1]) / std[1]
            data[2 * plane + i] = (Color.red(c) / 255f - mean[2]) / std[2]
        }
        val inputName = session.inputNames.first()
        val tensor = OnnxTensor.createTensor(
            environment, FloatBuffer.wrap(data), longArrayOf(1, 3, dh.toLong(), dw.toLong())
        )
        val prob: Array<FloatArray>
        try {
            session.run(mapOf(inputName to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val output = result[0].value as Array<Array<Array<FloatArray>>>
                prob = output[0][0]
            }
        } finally {
            tensor.close()
        }
        val mapH = prob.size
        val mapW = if (mapH > 0) prob[0].size else 0
        if (mapW == 0) return emptyList()
        val scaleX = bitmap.width.toFloat() / mapW
        val scaleY = bitmap.height.toFloat() / mapH
        val visited = BooleanArray(mapW * mapH)
        val boxes = mutableListOf<Box>()
        val stack = IntArray(mapW * mapH)
        for (start in 0 until mapW * mapH) {
            if (visited[start]) continue
            visited[start] = true
            if (prob[start / mapW][start % mapW] <= 0.3f) continue
            var sp = 0
            stack[sp++] = start
            var minX = mapW
            var maxX = 0
            var minY = mapH
            var maxY = 0
            var count = 0
            var scoreSum = 0f
            while (sp > 0) {
                val idx = stack[--sp]
                val x = idx % mapW
                val y = idx / mapW
                count++
                scoreSum += prob[y][x]
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
                val neighbors = intArrayOf(idx - 1, idx + 1, idx - mapW, idx + mapW)
                for (n in neighbors) {
                    if (n < 0 || n >= mapW * mapH || visited[n]) continue
                    val nx = n % mapW
                    if (kotlin.math.abs(nx - x) > 1) continue
                    visited[n] = true
                    if (prob[n / mapW][nx] > 0.3f) stack[sp++] = n
                }
            }
            if (count < 8 || scoreSum / count < 0.5f) continue
            val w = (maxX - minX + 1) * scaleX
            val h = (maxY - minY + 1) * scaleY
            if (w < 12f || h < 8f) continue
            // جعبهٔ مدل کمی کوچک‌تر از خود متن است؛ به اندازهٔ استاندارد Paddle بازش می‌کنیم.
            val expand = (w * h * 1.5f) / (2f * (w + h))
            val padX = min(expand, h * 1.2f)
            val padY = min(expand, h * 0.6f)
            boxes.add(
                Box(
                    left = max(0, (minX * scaleX - padX).toInt()),
                    top = max(0, (minY * scaleY - padY).toInt()),
                    right = min(bitmap.width, ((maxX + 1) * scaleX + padX).toInt()),
                    bottom = min(bitmap.height, ((maxY + 1) * scaleY + padY).toInt())
                )
            )
        }
        return mergeBoxes(boxes).take(60)
    }

    // تکه‌های یک خط (مثل مبلغ و تومان) کنار هم یکی می‌شوند تا با هم خوانده شوند.
    private fun mergeBoxes(boxes: List<Box>): List<Box> {
        val sorted = boxes.sortedWith(compareBy({ it.top }, { it.left }))
        val merged = mutableListOf<Box>()
        for (box in sorted) {
            val target = merged.lastOrNull { other ->
                val overlap = min(other.bottom, box.bottom) - max(other.top, box.top)
                val gap = max(box.left - other.right, other.left - box.right)
                overlap > min(other.height, box.height) * 0.5f &&
                    gap < max(other.height, box.height) * 1.5f
            }
            if (target == null) {
                merged.add(Box(box.left, box.top, box.right, box.bottom))
            } else {
                target.left = min(target.left, box.left)
                target.top = min(target.top, box.top)
                target.right = max(target.right, box.right)
                target.bottom = max(target.bottom, box.bottom)
            }
        }
        return merged.sortedWith(compareBy({ it.top }, { -it.left }))
    }

    // خواندن یک خط متن با مدل عربی؛ خروجی CTC است و حروف فارسی برعکسِ ترتیب منطقی می‌آیند.
    private fun recognize(bitmap: Bitmap, box: Box): String? {
        val session = recSession ?: return null
        val environment = env ?: return null
        if (box.width < 8 || box.height < 8) return null
        val crop = Bitmap.createBitmap(bitmap, box.left, box.top, box.width, box.height)
        val targetH = 48
        val targetW = (targetH.toFloat() * box.width / box.height).roundToInt()
            .coerceIn(16, 960)
        val resized = Bitmap.createScaledBitmap(crop, targetW, targetH, true)
        if (crop !== bitmap) crop.recycle()
        val pixels = IntArray(targetW * targetH)
        resized.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        resized.recycle()
        val plane = targetW * targetH
        val data = FloatArray(3 * plane)
        for (i in pixels.indices) {
            val c = pixels[i]
            data[i] = (Color.blue(c) / 255f - 0.5f) / 0.5f
            data[plane + i] = (Color.green(c) / 255f - 0.5f) / 0.5f
            data[2 * plane + i] = (Color.red(c) / 255f - 0.5f) / 0.5f
        }
        val inputName = session.inputNames.first()
        val tensor = OnnxTensor.createTensor(
            environment, FloatBuffer.wrap(data),
            longArrayOf(1, 3, targetH.toLong(), targetW.toLong())
        )
        val steps: Array<FloatArray>
        try {
            session.run(mapOf(inputName to tensor)).use { result ->
                @Suppress("UNCHECKED_CAST")
                val output = result[0].value as Array<Array<FloatArray>>
                steps = output[0]
            }
        } finally {
            tensor.close()
        }
        val sb = StringBuilder()
        var prev = -1
        var probSum = 0f
        var probCount = 0
        for (step in steps) {
            var best = 0
            var bestVal = step[0]
            for (i in 1 until step.size) {
                if (step[i] > bestVal) {
                    bestVal = step[i]
                    best = i
                }
            }
            if (best != 0 && best != prev) {
                when {
                    best - 1 < dict.size -> sb.append(dict[best - 1])
                    best - 1 == dict.size -> sb.append(' ')
                }
                if (bestVal in 0f..1f) {
                    probSum += bestVal
                    probCount++
                }
            }
            prev = best
        }
        if (probCount > 0 && probSum / probCount < 0.3f) return null
        val text = restoreRtlOrder(sb.toString()).trim()
        if (text.none { it.isLetterOrDigit() }) return null
        return text
    }

    // مدل خط فارسی را از چپ به راست می‌خواند، پس حروف برعکس می‌آیند؛
    // کل خط برگردانده می‌شود ولی عددها و کلمه‌های لاتین سر جایشان می‌مانند.
    private fun restoreRtlOrder(text: String): String {
        val reversed = text.reversed()
        val runRegex = Regex(
            "[0-9\\u06F0-\\u06F9\\u0660-\\u0669A-Za-z]+" +
                "(?:[.,\\u066C:/+\\-][0-9\\u06F0-\\u06F9\\u0660-\\u0669A-Za-z]+)*"
        )
        return runRegex.replace(reversed) { it.value.reversed() }
    }
}
