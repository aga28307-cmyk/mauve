package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.data.AiAdvisorResult
import com.example.kinopoisk.data.AiModelOption
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.RecommendedMovie
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.MauveInsetOptionRow
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSwipeTones
import com.example.kinopoisk.ui.components.MauveTelegramSwipeRow
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.components.TelegramSwipeAction
import com.example.kinopoisk.ui.components.TelegramSwipeGroupState
import com.example.kinopoisk.ui.components.rememberTelegramSwipeGroupState
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

private val AiQuickPrompts = listOf(
    "Запутанный триллер с неожиданной концовкой",
    "Фантастика про космос и время",
    "Спокойная комедия на вечер",
    "Сильная драма со смыслом",
    "Сериал на выходные",
    "Аниме с сильным сюжетом"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiMovieAdvisorBottomSheet(
    prompt: String,
    selectedModel: AiModelOption,
    geminiApiKey: String,
    isThinking: Boolean,
    result: AiAdvisorResult?,
    onPromptChange: (String) -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    onGeminiKeyChange: (String) -> Unit,
    onSubmit: (String?) -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit,
    onAddToWishlist: (CatalogMovie) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassStrongFill,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.textMuted.copy(alpha = 0.5f))
            )
        }
    ) {
        AiMovieAdvisorContent(
            prompt = prompt,
            selectedModel = selectedModel,
            geminiApiKey = geminiApiKey,
            isThinking = isThinking,
            result = result,
            onPromptChange = onPromptChange,
            onSelectModel = onSelectModel,
            onGeminiKeyChange = onGeminiKeyChange,
            onSubmit = onSubmit,
            onPlayMovie = { movie ->
                onDismiss()
                onPlayMovie(movie)
            },
            onAddToWishlist = onAddToWishlist,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 10.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMovieAdvisorContent(
    prompt: String,
    selectedModel: AiModelOption,
    geminiApiKey: String,
    isThinking: Boolean,
    result: AiAdvisorResult?,
    onPromptChange: (String) -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    onGeminiKeyChange: (String) -> Unit,
    onSubmit: (String?) -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit,
    onAddToWishlist: (CatalogMovie) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Подбор по описанию",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = "Опишите настроение, сюжет или похожие фильмы",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        // Inset Grouped Model Selector (single native checkmark)
        TelegramGroupedSection(title = "Модель") {
            AiModelOption.entries.forEachIndexed { index, option ->
                MauveInsetOptionRow(
                    title = option.title,
                    subtitle = option.description,
                    selected = selectedModel == option,
                    onClick = { onSelectModel(option) },
                    showDivider = index < AiModelOption.entries.lastIndex
                )
            }
        }

        if (selectedModel == AiModelOption.GEMINI_FLASH) {
            Surface(
                shape = RoundedCornerShape(MauveTokens.RadiusInput),
                color = colors.surface,
                border = BorderStroke(
                    1.dp,
                    if (geminiApiKey.isNotBlank()) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (geminiApiKey.isEmpty()) {
                            Text(
                                text = "Gemini API Key (опционально)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        BasicTextField(
                            value = geminiApiKey,
                            onValueChange = onGeminiKeyChange,
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Calm Quick Prompts
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            AiQuickPrompts.forEach { suggestion ->
                Surface(
                    onClick = {
                        onPromptChange(suggestion)
                        onSubmit(suggestion)
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceSecondaryButton,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Multi-line Prompt Input
        Surface(
            shape = RoundedCornerShape(MauveTokens.RadiusCard),
            color = colors.surface,
            border = BorderStroke(
                1.dp,
                if (prompt.isNotBlank()) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 92.dp, max = 160.dp)
        ) {
            Box(modifier = Modifier.padding(14.dp)) {
                if (prompt.isEmpty()) {
                    Text(
                        text = "Например: мрачный детектив в дождливом городе или фантастика в духе Интерстеллара",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = prompt,
                    onValueChange = onPromptChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (isThinking) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Подбираем фильмы...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            MauvePrimaryButton(
                text = "Подобрать",
                enabled = prompt.isNotBlank(),
                onClick = { onSubmit(null) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (result != null) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = result.usedModelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent
                    )
                    Text(
                        text = result.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
            }

            if (result.recommendations.isNotEmpty()) {
                val swipeGroupState = rememberTelegramSwipeGroupState()
                TelegramGroupedSection(title = "Результаты") {
                    result.recommendations.forEachIndexed { index, rec ->
                        AiRecommendedMovieRow(
                            rec = rec,
                            swipeGroupState = swipeGroupState,
                            onPlay = { onPlayMovie(rec.movie) },
                            onAddToWishlist = { onAddToWishlist(rec.movie) },
                            showDivider = index < result.recommendations.lastIndex
                        )
                    }
                }
                Text(
                    text = "Свайп вправо — в желания · свайп влево — действия",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun AiRecommendedMovieRow(
    rec: RecommendedMovie,
    swipeGroupState: TelegramSwipeGroupState,
    onPlay: () -> Unit,
    onAddToWishlist: () -> Unit,
    showDivider: Boolean
) {
    val colors = CinemaTheme.colors
    val movie = rec.movie

    val leadingAction = TelegramSwipeAction(
        label = "Желания",
        icon = Icons.Rounded.AddTask,
        backgroundColor = MauveSwipeTones.accentBg(colors),
        contentColor = MauveSwipeTones.accentFg(colors),
        onClick = onAddToWishlist
    )

    val trailingActions = listOf(
        TelegramSwipeAction(
            label = "Смотреть",
            icon = Icons.Rounded.PlayArrow,
            backgroundColor = MauveSwipeTones.primaryBg(colors),
            contentColor = MauveSwipeTones.primaryFg(colors),
            onClick = onPlay
        ),
        TelegramSwipeAction(
            label = "Желания",
            icon = Icons.Rounded.AddTask,
            backgroundColor = MauveSwipeTones.secondaryBg(colors),
            contentColor = MauveSwipeTones.secondaryFg(colors),
            onClick = onAddToWishlist
        )
    )

    MauveTelegramSwipeRow(
        itemKey = "ai_${movie.kpId}",
        leadingAction = leadingAction,
        trailingActions = trailingActions,
        groupState = swipeGroupState,
        enableFullSwipeTrailing = false,
        showDivider = showDivider,
        dividerStartPadding = 70.dp,
        onClick = onPlay
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 60.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                MoviePosterArtwork(movie = movie, compact = true, modifier = Modifier.fillMaxSize())
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = listOfNotNull(
                        "${rec.matchPercent}%",
                        movie.formattedRating.takeIf { it.isNotBlank() },
                        movie.year.takeIf { it > 0 }?.toString()
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )

                Text(
                    text = rec.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Смотреть",
                    tint = colors.onAccent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
