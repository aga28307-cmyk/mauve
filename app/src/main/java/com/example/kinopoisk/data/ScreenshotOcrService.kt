package com.example.kinopoisk.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import com.example.kinopoisk.ui.theme.PerformanceTier
import com.example.kinopoisk.ui.theme.evaluateSystemPerformanceTier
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
    private val httpClient: OkHttpClient = defaultClient(),
    private val apiKeyProvider: () -> String = { DEFAULT_OCR_API_KEY }
) {
    private val mapAdapter = Moshi.Builder().build().adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    internal sealed interface OcrParseOutcome {
        data class Success(val text: String) : OcrParseOutcome
        data class Empty(val hint: String? = null) : OcrParseOutcome
        data class ApiError(val message: String, val isRateOrSizeLimit: Boolean) : OcrParseOutcome
    }

    suspend fun extractTextFromImage(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jpegBytes = loadAndPreprocessBitmap(context, uri)
                    ?: error("Не удалось прочитать выбранное изображение")

                // Engine 1 natively supports Cyrillic (rus) + Latin simultaneously.
                // Engine 2 does NOT support Cyrillic and mangles Russian letters into Latin lookalikes.
                when (val primary = runOcrRequest(jpegBytes, language = "rus", engine = "1")) {
                    is OcrParseOutcome.Success -> return@runCatching primary.text
                    is OcrParseOutcome.ApiError -> {
                        // Do not waste a second request if the server already returned a rate/size/auth error
                        if (primary.isRateOrSizeLimit) {
                            error(primary.message)
                        }
                    }
                    is OcrParseOutcome.Empty -> Unit
                }

                // Fallback to Engine 2 (Latin) if Engine 1 returned empty (e.g. stylized English posters)
                when (val fallback = runOcrRequest(jpegBytes, language = "eng", engine = "2")) {
                    is OcrParseOutcome.Success -> fallback.text
                    is OcrParseOutcome.ApiError -> error(fallback.message)
                    is OcrParseOutcome.Empty -> error("На скриншоте не удалось распознать названия фильмов")
                }
            }
        }

    private fun runOcrRequest(
        jpegBytes: ByteArray,
        language: String,
        engine: String
    ): OcrParseOutcome {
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
            .header("apikey", apiKeyProvider())
            .post(requestBody)
            .build()

        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (response.code == 429) {
                    return OcrParseOutcome.ApiError(
                        "Превышен лимит запросов OCR. Попробуйте через минуту или вставьте текст вручную.",
                        isRateOrSizeLimit = true
                    )
                }
                if (!response.isSuccessful) {
                    return OcrParseOutcome.ApiError(
                        "Сервис распознавания временно недоступен (HTTP ${response.code}).",
                        isRateOrSizeLimit = false
                    )
                }
                parseOcrOutcome(response.body.string())
            }
        }.getOrElse { err ->
            OcrParseOutcome.ApiError(
                err.message ?: "Ошибка сети при распознавании скриншота.",
                isRateOrSizeLimit = false
            )
        }
    }

    internal fun parseOcrOutcome(rawJson: String): OcrParseOutcome {
        val map = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull()
            ?: return OcrParseOutcome.ApiError("Некорректный ответ OCR-сервиса.", isRateOrSizeLimit = false)

        val isErrored = (map["IsErroredOnProcessing"] as? Boolean) == true
        val exitCode = (map["OCRExitCode"] as? Number)?.toInt() ?: 1
        if (isErrored || exitCode >= 3) {
            val rawErr = when (val errField = map["ErrorMessage"]) {
                is List<*> -> errField.filterIsInstance<String>().joinToString(" ").trim()
                is String -> errField.trim()
                else -> (map["ErrorDetails"] as? String).orEmpty().trim()
            }
            val lower = rawErr.lowercase()
            val isLimit = lower.contains("limit") ||
                lower.contains("size") ||
                lower.contains("1024") ||
                lower.contains("maximum") ||
                lower.contains("rate") ||
                lower.contains("key")
            val humanMsg = when {
                lower.contains("size") || lower.contains("1024") ->
                    "Скриншот слишком большой для OCR. Попробуйте обрезать изображение."
                lower.contains("limit") || lower.contains("rate") ->
                    "Сервис OCR временно перегружен. Повторите чуть позже или вставьте текст."
                rawErr.isNotBlank() -> "Ошибка OCR: $rawErr"
                else -> "Сервис OCR вернул ошибку обработки."
            }
            return OcrParseOutcome.ApiError(humanMsg, isRateOrSizeLimit = isLimit)
        }

        val parsedResults = map["ParsedResults"] as? List<*> ?: return OcrParseOutcome.Empty()
        val raw = parsedResults.mapNotNull { entry ->
            (entry as? Map<*, *>)?.get("ParsedText") as? String
        }.joinToString("\n")
        val cleaned = sanitizeOcrText(raw)
        return if (!cleaned.isNullOrBlank()) {
            OcrParseOutcome.Success(cleaned)
        } else {
            OcrParseOutcome.Empty()
        }
    }

    internal fun parseOcrResponseText(rawJson: String): String? {
        return when (val outcome = parseOcrOutcome(rawJson)) {
            is OcrParseOutcome.Success -> outcome.text
            else -> null
        }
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
        val isEco = runCatching {
            evaluateSystemPerformanceTier(context) == PerformanceTier.ECO
        }.getOrDefault(false)
        val maxDimPx = if (isEco) ECO_MAX_DIMENSION_PX else MAX_DIMENSION_PX

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val origWidth = boundsOptions.outWidth
        val origHeight = boundsOptions.outHeight
        if (origWidth <= 0 || origHeight <= 0) return null

        var sampleSize = 1
        val maxOrig = max(origWidth, origHeight)
        while (maxOrig / sampleSize > maxDimPx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = if (isEco) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val maxSide = max(decoded.width, decoded.height)
        val scaled = if (maxSide > maxDimPx) {
            val ratio = maxDimPx.toFloat() / maxSide.toFloat()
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
        var prepared = enhanceForOcr(scaled)
        if (prepared !== scaled) scaled.recycle()

        // Adaptively compress (and downscale if still > 950 KB) to guarantee <= 1 MB ocr.space free limit
        var bytes = ByteArray(0)
        try {
            for (scaleStep in 0..2) {
                for (quality in intArrayOf(86, 74, 62, 50)) {
                    val out = ByteArrayOutputStream()
                    prepared.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    bytes = out.toByteArray()
                    if (bytes.size <= MAX_UPLOAD_BYTES) {
                        return bytes
                    }
                }
                if (scaleStep < 2) {
                    val nextW = (prepared.width * 0.78f).roundToInt().coerceAtLeast(320)
                    val nextH = (prepared.height * 0.78f).roundToInt().coerceAtLeast(320)
                    val smaller = Bitmap.createScaledBitmap(prepared, nextW, nextH, true)
                    if (smaller !== prepared) {
                        prepared.recycle()
                        prepared = smaller
                    }
                }
            }
            return bytes
        } finally {
            if (!prepared.isRecycled) prepared.recycle()
        }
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
        private const val DEFAULT_OCR_API_KEY = "helloworld"
        private const val MAX_DIMENSION_PX = 1600
        private const val ECO_MAX_DIMENSION_PX = 1024
        private const val MAX_UPLOAD_BYTES = 950_000
        private const val DARK_LUMA_THRESHOLD = 115f

        private fun defaultClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(24, TimeUnit.SECONDS)
                .writeTimeout(24, TimeUnit.SECONDS)
                .callTimeout(32, TimeUnit.SECONDS)
                .build()
        }
    }
}
