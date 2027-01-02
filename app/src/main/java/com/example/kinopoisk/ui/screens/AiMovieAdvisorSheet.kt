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
import androidx.compose.material.icons.rounded.DeleteSweep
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
import com.example.kinopoisk.data.AiAdvisorMode
import com.example.kinopoisk.data.AiAdvisorResult
import com.example.kinopoisk.data.AiChatTurn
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

private val AiFollowUpChips = listOf(
    "Покороче (до 2 часов)",
    "Без ужасов",
    "Новее (после 2020)",
    "Ещё другие варианты",
    "Только сериалы"
)

private val AiMovieForTwoPresets = listOf(
    "Фантастика" to "Комедия",
    "Триллер" to "Мелодрама",
    "Криминал" to "Приключения",
    "Аниме" to "Драма"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiMovieAdvisorBottomSheet(
    prompt: String,
    partnerPrompt: String = "",
    mode: AiAdvisorMode = AiAdvisorMode.CHAT,
    chatHistory: List<AiChatTurn> = emptyList(),
    selectedModel: AiModelOption,
    geminiApiKey: String,
    isThinking: Boolean,
    result: AiAdvisorResult?,
    onSelectMode: (AiAdvisorMode) -> Unit = {},
    onPromptChange: (String) -> Unit,
    onPartnerPromptChange: (String) -> Unit = {},
    onClearChat: () -> Unit = {},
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
            partnerPrompt = partnerPrompt,
            mode = mode,
            chatHistory = chatHistory,
            selectedModel = selectedModel,
            geminiApiKey = geminiApiKey,
            isThinking = isThinking,
            result = result,
            onSelectMode = onSelectMode,
            onPromptChange = onPromptChange,
            onPartnerPromptChange = onPartnerPromptChange,
            onClearChat = onClearChat,
            onSelectModel = onSelectModel,
            onGeminiKeyChange = onGeminiKeyChange,
            onSubmit = onSubmit,
            onPlayMovie = onPlayMovie,
            onAddToWishlist = onAddToWishlist
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMovieAdvisorContent(
    prompt: String,
    partnerPrompt: String = "",
    mode: AiAdvisorMode = AiAdvisorMode.CHAT,
    chatHistory: List<AiChatTurn> = emptyList(),
    selectedModel: AiModelOption,
    geminiApiKey: String,
    isThinking: Boolean,
    result: AiAdvisorResult?,
    onSelectMode: (AiAdvisorMode) -> Unit = {},
    onPromptChange: (String) -> Unit,
    onPartnerPromptChange: (String) -> Unit = {},
    onClearChat: () -> Unit = {},
    onSelectModel: (AiModelOption) -> Unit,
    onGeminiKeyChange: (String) -> Unit,
    onSubmit: (String?) -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit,
    onAddToWishlist: (CatalogMovie) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "KinoAI",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            if (chatHistory.isNotEmpty()) {
                Surface(
                    onClick = onClearChat,
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceSecondaryButton,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Новый диалог",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Сброс",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Mode switcher: Диалог | На двоих | По сюжету (#18 / #35)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AiAdvisorMode.entries.forEach { option ->
                val active = option == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) colors.accent else colors.surface)
                        .clickable { onSelectMode(option) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) colors.onAccent else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Compact Model Selector (Inset Grouped)
        TelegramGroupedSection(title = "Модель") {
            AiModelOption.entries.forEachIndexed { idx, model ->
                MauveInsetOptionRow(
                    title = model.title,
                    subtitle = model.description,
                    selected = model == selectedModel,
                    onClick = { onSelectModel(model) },
                    showDivider = idx < AiModelOption.entries.lastIndex
                )
            }
        }

        if (selectedModel == AiModelOption.GEMINI_FLASH) {
            Surface(
                shape = RoundedCornerShape(MauveTokens.RadiusCard),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (geminiApiKey.isEmpty()) {
                            Text(
                                text = "API-ключ Google AI Studio (опционально)",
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

        // Conversation history (multi-turn chat bubbles)
        if (chatHistory.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                chatHistory.takeLast(6).forEach { turn ->
                    if (turn.isUser) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.accentSoft,
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    } else {
                        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(13.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = turn.result?.usedModelLabel ?: selectedModel.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent
                                )
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mode-specific quick suggestions or refinement chips
        if (mode == AiAdvisorMode.MOVIE_FOR_TWO) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                AiMovieForTwoPresets.forEach { (a, b) ->
                    Surface(
                        onClick = {
                            onPromptChange(a)
                            onPartnerPromptChange(b)
                            onSubmit("$a + $b")
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceSecondaryButton,
                        border = BorderStroke(1.dp, colors.cardBorder)
                    ) {
                        Text(
                            text = "$a + $b",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        } else if (mode == AiAdvisorMode.CHAT && chatHistory.isEmpty()) {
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
        } else if (mode == AiAdvisorMode.CHAT && chatHistory.isNotEmpty() && !isThinking) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                AiFollowUpChips.forEach { followUp ->
                    Surface(
                        onClick = { onSubmit(followUp) },
                        shape = RoundedCornerShape(10.dp),
                        color = colors.accentSoft,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = followUp,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Inputs: dual fields for Movie-for-Two, single multi-line input for Chat / Forgotten Plot
        if (mode == AiAdvisorMode.MOVIE_FOR_TWO) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(MauveTokens.RadiusCard),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        if (prompt.isEmpty()) {
                            Text(
                                text = "Вкус 1 (напр. космос)",
                                style = MaterialTheme.typography.bodySmall,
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
                Surface(
                    shape = RoundedCornerShape(MauveTokens.RadiusCard),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        if (partnerPrompt.isEmpty()) {
                            Text(
                                text = "Вкус 2 (напр. комедия)",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        BasicTextField(
                            value = partnerPrompt,
                            onValueChange = onPartnerPromptChange,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(MauveTokens.RadiusCard),
                color = colors.surface,
                border = BorderStroke(
                    1.dp,
                    if (prompt.isNotBlank()) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 78.dp, max = 140.dp)
            ) {
                Box(modifier = Modifier.padding(14.dp)) {
                    if (prompt.isEmpty()) {
                        Text(
                            text = mode.placeholder,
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
        }

        val canSubmit = if (mode == AiAdvisorMode.MOVIE_FOR_TWO) {
            prompt.isNotBlank() || partnerPrompt.isNotBlank()
        } else {
            prompt.isNotBlank()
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
                text = when (mode) {
                    AiAdvisorMode.CHAT -> if (chatHistory.isEmpty()) "Подобрать" else "Уточнить"
                    AiAdvisorMode.MOVIE_FOR_TWO -> "Найти компромисс"
                    AiAdvisorMode.FORGOTTEN_PLOT -> "Угадать фильм"
                },
                enabled = canSubmit,
                onClick = { onSubmit(null) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (result != null && result.recommendations.isNotEmpty()) {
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

        Spacer(Modifier.height(10.dp))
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
    MauveTelegramSwipeRow(
        itemKey = "ai_${rec.movie.kpId}",
        groupState = swipeGroupState,
        leadingAction = TelegramSwipeAction(
            icon = Icons.Rounded.AddTask,
            label = "Желания",
            backgroundColor = MauveSwipeTones.primaryBg(colors),
            contentColor = MauveSwipeTones.primaryFg(colors),
            onClick = onAddToWishlist
        ),
        trailingActions = listOf(
            TelegramSwipeAction(
                icon = Icons.Rounded.PlayArrow,
                label = "Смотреть",
                backgroundColor = MauveSwipeTones.primaryBg(colors),
                contentColor = MauveSwipeTones.primaryFg(colors),
                onClick = onPlay
            ),
            TelegramSwipeAction(
                icon = Icons.Rounded.AddTask,
                label = "Желания",
                backgroundColor = MauveSwipeTones.secondaryBg(colors),
                contentColor = MauveSwipeTones.secondaryFg(colors),
                onClick = onAddToWishlist
            )
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPlay)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 68.dp)
                        .clip(RoundedCornerShape(9.dp))
                ) {
                    MoviePosterArtwork(
                        movie = rec.movie,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = rec.movie.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            "${rec.matchPercent}%",
                            rec.movie.year.takeIf { it > 0 }?.toString(),
                            rec.movie.formattedRating.takeIf { it.isNotBlank() }?.let { "КП $it" }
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
            }

            if (showDivider) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 74.dp)
                        .height(0.6.dp)
                        .background(colors.divider)
                )
            }
        }
    }
}
