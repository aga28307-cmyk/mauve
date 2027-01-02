package com.example.kinopoisk.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.domain.MediaType
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

private val PosterFrameShape = RoundedCornerShape(14.dp)
private val PosterBadgeShape = RoundedCornerShape(8.dp)
private val PosterScrimBrush = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.22f),
    0.35f to Color.Transparent,
    0.72f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.62f)
)
private val PosterFallbackBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF2B1E25),
        Color(0xFF171014),
        Color(0xFF0E090C)
    )
)
private val PosterDecodeSizeFull = Size(480, 720)
private val PosterDecodeSizeCompact = Size(180, 260)

@Composable
fun MoviePosterCard(
    movie: CatalogMovie,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val metaLine = remember(movie.kpId, movie.year, movie.genres, movie.mediaType) {
        buildList {
            if (movie.year > 0) add(movie.year.toString())
            movie.genres.firstOrNull()?.takeIf { it.isNotBlank() }?.let(::add)
        }.joinToString(" · ").ifBlank { movie.mediaTypeLabel }
    }

    Column(
        modifier = modifier
            .clip(PosterFrameShape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(PosterFrameShape)
                .border(1.dp, colors.cardBorder, PosterFrameShape)
        ) {
            MoviePosterArtwork(
                movie = movie,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PosterScrimBrush)
            )

            if (movie.mediaType == MediaType.SERIES) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .clip(PosterBadgeShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), PosterBadgeShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Сериал",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFF2E9EE)
                    )
                }
            }

            if (movie.ratingKp > 0.0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(PosterBadgeShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.14f), PosterBadgeShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = movie.formattedRating,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF2E9EE)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MoviePosterArtwork(
    movie: CatalogMovie,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    if (LocalInspectionMode.current) {
        MoviePosterFallback(movie = movie, compact = compact, modifier = modifier)
        return
    }

    val context = LocalContext.current
    val request = remember(context, movie.posterUrl, compact) {
        ImageRequest.Builder(context)
            .data(movie.posterUrl)
            .size(if (compact) PosterDecodeSizeCompact else PosterDecodeSizeFull)
            .precision(Precision.INEXACT)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(200)
            .build()
    }

    Box(modifier = modifier) {
        MoviePosterFallback(
            movie = movie,
            compact = compact,
            modifier = Modifier.fillMaxSize()
        )
        AsyncImage(
            model = request,
            contentDescription = movie.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun MoviePosterFallback(
    movie: CatalogMovie,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Box(
        modifier = modifier
            .background(PosterFallbackBrush)
            .padding(if (compact) 6.dp else 12.dp)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(if (compact) 26.dp else 44.dp)
                .clip(RoundedCornerShape(if (compact) 8.dp else 12.dp))
                .background(colors.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (movie.mediaType == MediaType.SERIES) {
                    Icons.Rounded.Tv
                } else {
                    Icons.Rounded.LocalMovies
                },
                contentDescription = null,
                tint = colors.accent.copy(alpha = 0.72f),
                modifier = Modifier.size(if (compact) 15.dp else 22.dp)
            )
        }

        if (!compact && movie.originalTitle.isNotBlank()) {
            Text(
                text = movie.originalTitle,
                style = MaterialTheme.typography.labelSmall,
                color = MauveTokens.TextSecondary.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
    }
}

/**
 * Quiet monochrome rating text tag (no bright neon capsules or colored dots).
 */
@Composable
fun RatingPill(
    @Suppress("UNUSED_PARAMETER")
    rating: Double,
    formatted: String,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = colors.surfaceSecondaryButton,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatted,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent
            )
        }
    }
}
