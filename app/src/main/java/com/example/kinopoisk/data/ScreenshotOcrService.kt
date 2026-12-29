package com.example.kinopoisk.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

class ScreenshotOcrService(
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val mapAdapter = Moshi.Builder().build().adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    suspend fun extractTextFromImage(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jpegBytes = loadAndPreprocessBitmap(context, uri)
                    ?: error("Не удалось прочитать выбранное изображение")

                // Engine 1 natively supports Cyrillic (rus) + Latin simultaneously.
                // Engine 2 does NOT support Cyrillic and mangles Russian letters into Latin lookalikes.
                val primaryText = runOcrRequest(
                    jpegBytes = jpegBytes,
                    language = "rus",
                    engine = "1"
                )
                if (!primaryText.isNullOrBlank()) {
                    return@runCatching primaryText
                }

                // Fallback to Engine 2 (auto/Latin) if Engine 1 returned empty (e.g. stylized English posters)
                val fallbackText = runOcrRequest(
                    jpegBytes = jpegBytes,
                    language = "eng",
                    engine = "2"
                )
                fallbackText?.takeIf { it.isNotBlank() }
                    ?: error("На скриншоте не удалось распознать названия фильмов")
            }
        }

    private fun runOcrRequest(
        jpegBytes: ByteArray,
        language: String,
        engine: String
    ): String? {
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("language", language)
            .addFormDataPart("OCREngine", engine)
            .addFormDataPart("scale", "true")
            .addFormDataPart("isTable", "true")
            .addFormDataPart("detectOrientation", "true")
            .addFormDataPart("isOverlayRequired", "false")
            .addFormDataPart(
                "file",
                "wishlist_screenshot.jpg",
                jpegBytes.toRequestBody("image/jpeg".toMediaType())
            )
            .build()

        val request = Request.Builder()
            .url(OCR_ENDPOINT)
            .header("apikey", PUBLIC_API_KEY)
            .post(requestBody)
            .build()

        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                parseOcrResponseText(response.body.string())
            }
        }.getOrNull()
    }

    internal fun parseOcrResponseText(rawJson: String): String? {
        val map = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return null
        val parsedResults = map["ParsedResults"] as? List<*> ?: return null
        val raw = parsedResults.mapNotNull { entry ->
            (entry as? Map<*, *>)?.get("ParsedText") as? String
        }.joinToString("\n")
        return sanitizeOcrText(raw)
    }

    internal fun sanitizeOcrText(raw: String): String? {
        val cleaned = raw
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .map { it.trim() }
            .filterNot { line ->
                line.isEmpty() ||
                    line.startsWith("[Note:", ignoreCase = true) ||
                    line.contains("ocr.space/ocrapi", ignoreCase = true) ||
                    line.contains("helloworld", ignoreCase = true)
            }
            .joinToString("\n")
            .trim()
        return cleaned.takeIf { it.isNotBlank() }
    }

    private fun loadAndPreprocessBitmap(context: Context, uri: Uri): ByteArray? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val origWidth = boundsOptions.outWidth
        val origHeight = boundsOptions.outHeight
        if (origWidth <= 0 || origHeight <= 0) return null

        var sampleSize = 1
        val maxOrig = max(origWidth, origHeight)
        while (maxOrig / sampleSize > MAX_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val maxSide = max(decoded.width, decoded.height)
        val scaled = if (maxSide > MAX_DIMENSION_PX) {
            val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        // Dark-mode screenshots (white text on dark background) hurt OCR Engine 1 accuracy.
        // Auto-detect dark background and invert + boost contrast to crisp dark text on white.
        val prepared = enhanceForOcr(scaled)
        if (prepared !== scaled) scaled.recycle()

        val out = ByteArrayOutputStream()
        prepared.compress(Bitmap.CompressFormat.JPEG, 88, out)
        prepared.recycle()
        return out.toByteArray()
    }

    private fun enhanceForOcr(source: Bitmap): Bitmap {
        val isDarkScreenshot = estimateAverageLuma(source) < DARK_LUMA_THRESHOLD
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val gray = ColorMatrix().apply { setSaturation(0f) }
        val contrast = 1.35f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val adjust = if (isDarkScreenshot) {
            // Invert dark-mode UI to black text on light paper + boost contrast
            ColorMatrix(
                floatArrayOf(
                    -contrast, 0f, 0f, 0f, 255f - translate,
                    0f, -contrast, 0f, 0f, 255f - translate,
                    0f, 0f, -contrast, 0f, 255f - translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        } else {
            ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }
        gray.postConcat(adjust)
        paint.colorFilter = ColorMatrixColorFilter(gray)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private fun estimateAverageLuma(bitmap: Bitmap): Float {
        val stepX = (bitmap.width / 20).coerceAtLeast(1)
        val stepY = (bitmap.height / 20).coerceAtLeast(1)
        var sum = 0.0
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                sum += 0.299 * r + 0.587 * g + 0.114 * b
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count > 0) (sum / count).toFloat() else 128f
    }

    companion object {
        private const val OCR_ENDPOINT = "https://api.ocr.space/parse/image"
        private const val PUBLIC_API_KEY = "helloworld"
        private const val MAX_DIMENSION_PX = 1600
        private const val DARK_LUMA_THRESHOLD = 115f

        private fun defaultClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(24, TimeUnit.SECONDS)
                .writeTimeout(24, TimeUnit.SECONDS)
                .build()
        }
    }
}
