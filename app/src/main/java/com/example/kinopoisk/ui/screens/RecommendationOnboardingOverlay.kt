package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.kinopoisk.data.AiModelOption
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.auth.AuthUser
import com.example.kinopoisk.ui.components.KinoLogoMark
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.components.MauveInsetOptionRow
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.components.TelegramSettingsRow
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@Composable
fun RecommendationOnboardingDialog(
    initialBasis: RecommendationBasis,
    initialModel: AiModelOption,
    authUser: AuthUser? = null,
    onComplete: (RecommendationBasis, AiModelOption) -> Unit,
    onOpenSignIn: (RecommendationBasis, AiModelOption) -> Unit = { b, m -> onComplete(b, m) },
    onOpenRegister: (RecommendationBasis, AiModelOption) -> Unit = { b, m -> onComplete(b, m) }
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        RecommendationOnboardingContent(
            initialBasis = initialBasis,
            initialModel = initialModel,
            authUser = authUser,
            onComplete = onComplete,
            onOpenSignIn = onOpenSignIn,
            onOpenRegister = onOpenRegister
        )
    }
}

@Composable
fun RecommendationOnboardingContent(
    initialBasis: RecommendationBasis,
    initialModel: AiModelOption,
    authUser: AuthUser? = null,
    onComplete: (RecommendationBasis, AiModelOption) -> Unit,
    onOpenSignIn: (RecommendationBasis, AiModelOption) -> Unit = { b, m -> onComplete(b, m) },
    onOpenRegister: (RecommendationBasis, AiModelOption) -> Unit = { b, m -> onComplete(b, m) },
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    var selectedBasis by remember { mutableStateOf(initialBasis) }
    var selectedModel by remember { mutableStateOf(initialModel) }

    MauveBackdrop(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Compact Mauve Brand Mark + Natural Header & Short Subtitle
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KinoLogoMark(size = 36.dp)
                    Text(
                        text = "Mauve",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }

                Text(
                    text = "Добро пожаловать",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.textPrimary
                )

                Text(
                    text = "Войдите в аккаунт для синхронизации с ПК и выберите основу рекомендаций.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            // Section 0: Cloud Account Prompt (Sign In or Register right on first launch)
            TelegramGroupedSection(title = "Аккаунт и облако") {
                if (authUser == null) {
                    TelegramSettingsRow(
                        icon = Icons.Rounded.AccountCircle,
                        title = "Войти в аккаунт",
                        subtitle = "Восстановить фильмы, оценки и прогресс",
                        trailingText = "Вход",
                        onClick = { onOpenSignIn(selectedBasis, selectedModel) },
                        showDivider = true
                    )
                    TelegramSettingsRow(
                        icon = Icons.Rounded.PersonAdd,
                        title = "Создать аккаунт",
                        subtitle = "Бесплатная синхронизация телефона и ПК",
                        trailingText = "Новый",
                        highlighted = true,
                        onClick = { onOpenRegister(selectedBasis, selectedModel) }
                    )
                } else {
                    TelegramSettingsRow(
                        icon = Icons.Rounded.CloudDone,
                        title = authUser.effectiveName,
                        subtitle = "${authUser.email} · Синхронизация активна",
                        highlighted = true,
                        onClick = { onComplete(selectedBasis, selectedModel) }
                    )
                }
            }

            // Section 1: Single Inset Grouped block with divider and single native checkmark
            TelegramGroupedSection(title = "Откуда брать рекомендации?") {
                RecommendationBasis.entries.forEachIndexed { index, basis ->
                    MauveInsetOptionRow(
                        title = basis.title,
                        subtitle = basis.description,
                        selected = selectedBasis == basis,
                        onClick = { selectedBasis = basis },
                        showDivider = index < RecommendationBasis.entries.lastIndex
                    )
                }
            }

            // Section 2: Second Inset Grouped block (no sparkles in header)
            TelegramGroupedSection(title = "Модель подбора") {
                AiModelOption.entries.forEachIndexed { index, option ->
                    MauveInsetOptionRow(
                        title = option.title,
                        subtitle = option.description,
                        selected = selectedModel == option,
                        onClick = { selectedModel = option },
                        showDivider = index < AiModelOption.entries.lastIndex
                    )
                }
            }

            Spacer(Modifier.weight(1f, fill = false))

            // Flat Full-Width Primary CTA (#C9A6B6, 14.dp, #140E12 text)
            MauvePrimaryButton(
                text = if (authUser == null) "Продолжить без аккаунта" else "Продолжить",
                onClick = { onComplete(selectedBasis, selectedModel) },
                height = 52.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
