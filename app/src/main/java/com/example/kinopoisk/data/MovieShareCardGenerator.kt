package com.example.kinopoisk.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Generates a crisp 1080x1520 Mauve-styled PNG movie postcard (#32)
 * with poster artwork, Kinopoisk rating, personal rating, and genres,
 * ready to share via FileProvider into Telegram / Stories / Messengers.
 */
object MovieShareCardGenerator {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun generateAndShare(
        context: Context,
        movie: CatalogMovie,
        userRating: Int?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val posterBitmap = fetchPosterBitmap(movie.posterUrl)
            val cardBitmap = renderPostcardBitmap(movie, userRating, posterBitmap)
            posterBitmap?.recycle()

            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            // Keep cache tidy (max 8 recent cards)
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(7)?.forEach { it.delete() }

            val outFile = File(dir, "mauve_${movie.kpId}.png")
            FileOutputStream(outFile).use { fos ->
                cardBitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            cardBitmap.recycle()

            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, outFile)

            val caption = buildString {
                append(movie.title)
                if (movie.year > 0) append(" (${movie.year})")
                if (movie.formattedRating.isNotBlank()) append(" · КП ${movie.formattedRating}")
                if (userRating != null) append(" · Моя оценка: $userRating/10")
                append("\nhttps://www.kinopoisk.ru/${movie.pathSegment}/${movie.kpId}/")
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Поделиться открыткой фильма").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    private fun fetchPosterBitmap(url: String): Bitmap? {
        if (url.isBlank()) return null
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android) Mauve")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body.bytes()
                if (bytes.isEmpty()) return null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
    }

    internal fun renderPostcardBitmap(
        movie: CatalogMovie,
        userRating: Int?,
        poster: Bitmap?
    ): Bitmap {
        val w = 1080
        val h = 1520
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // 1. Mauve Tinted Dark gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(Color.parseColor("#3B2632"), Color.parseColor("#160E13"), Color.parseColor("#0B070A")),
                floatArrayOf(0f, 0.36f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        // 2. Rounded Poster Card centered in top half
        val posterW = 600f
        val posterH = 880f
        val posterLeft = (w - posterW) / 2f
        val posterTop = 108f
        val posterRect = RectF(posterLeft, posterTop, posterLeft + posterW, posterTop + posterH)
        val posterPath = Path().apply { addRoundRect(posterRect, 42f, 42f, Path.Direction.CW) }

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#241920") }
        canvas.drawPath(posterPath, cardBgPaint)

        if (poster != null) {
            canvas.save()
            canvas.clipPath(posterPath)
            val srcRatio = poster.width.toFloat() / poster.height.toFloat().coerceAtLeast(1f)
            val dstRatio = posterW / posterH
            val drawRect = if (srcRatio > dstRatio) {
                val scaledW = posterH * srcRatio
                val dx = (scaledW - posterW) / 2f
                RectF(posterLeft - dx, posterTop, posterLeft + posterW + dx, posterTop + posterH)
            } else {
                val scaledH = posterW / srcRatio
                val dy = (scaledH - posterH) / 2f
                RectF(posterLeft, posterTop - dy, posterLeft + posterW, posterTop + posterH + dy)
            }
            canvas.drawBitmap(poster, null, drawRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(65, 201, 166, 182)
        }
        canvas.drawPath(posterPath, borderPaint)

        // 3. Title (wrapped up to 2 lines)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F2E9EE")
            textSize = 62f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder
            .obtain(movie.title, 0, movie.title.length, titlePaint, w - 120)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(60f, posterTop + posterH + 56f)
        titleLayout.draw(canvas)
        canvas.restore()

        var curY = posterTop + posterH + 56f + titleLayout.height + 24f

        // 4. Meta subtitle (Year · Type · Genres)
        val metaText = listOfNotNull(
            movie.year.takeIf { it > 0 }?.toString(),
            movie.mediaTypeLabel,
            movie.genres.take(3).joinToString(" · ").takeIf { it.isNotBlank() }
        ).joinToString("  •  ")
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A58D99")
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        if (metaText.isNotBlank()) {
            canvas.drawText(metaText, w / 2f, curY + 34f, metaPaint)
            curY += 76f
        }

        // 5. Rating Pills (KP + My Rating)
        val pills = buildList {
            if (movie.formattedRating.isNotBlank()) add("КП  ${movie.formattedRating}" to true)
            if (userRating != null) add("Моя оценка  $userRating / 10" to false)
        }
        if (pills.isNotEmpty()) {
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 36f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val pillGap = 24f
            val pillPadH = 38f
            val pillH = 74f
            val widths = pills.map { pillTextPaint.measureText(it.first) + pillPadH * 2f }
            val totalW = widths.sum() + pillGap * (pills.size - 1)
            var x = (w - totalW) / 2f

            pills.forEachIndexed { idx, (label, isPrimary) ->
                val pw = widths[idx]
                val rect = RectF(x, curY, x + pw, curY + pillH)
                val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isPrimary) Color.parseColor("#C9A6B6") else Color.parseColor("#2A1D24")
                }
                canvas.drawRoundRect(rect, 22f, 22f, fill)
                if (!isPrimary) {
                    canvas.drawRoundRect(rect, 22f, 22f, borderPaint)
                }
                pillTextPaint.color = if (isPrimary) Color.parseColor("#140E12") else Color.parseColor("#F2E9EE")
                canvas.drawText(label, rect.centerX(), rect.centerY() + 13f, pillTextPaint)
                x += pw + pillGap
            }
        }

        // 6. Footer Mauve Brand Mark
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6E5A64")
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.14f
        }
        canvas.drawText("MAUVE CINEMA", w / 2f, h - 68f, brandPaint)

        return bmp
    }
}
