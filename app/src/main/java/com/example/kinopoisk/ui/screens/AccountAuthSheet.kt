package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kinopoisk.data.auth.AuthUser
import com.example.kinopoisk.data.sync.CloudSyncState
import com.example.kinopoisk.data.sync.SyncStatusMode
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSecondaryButton
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.components.TelegramSettingsRow
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppThemePreset
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.KinopoiskTheme
import com.example.kinopoisk.ui.theme.MauveTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class AuthSheetTab(val label: String) {
    SIGN_IN("Вход"),
    REGISTER("Регистрация"),
    RESET("Восстановить")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountAuthBottomSheet(
    authUser: AuthUser?,
    syncState: CloudSyncState,
    favoritesCount: Int,
    watchedCount: Int,
    ratingsCount: Int,
    wishlistCount: Int,
    isBusy: Boolean,
    errorMessage: String?,
    successMessage: String?,
    initialTabIndex: Int = 0,
    onRegister: (email: String, password: String, displayName: String) -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onSignInWithGoogle: () -> Unit = {},
    onSendPasswordReset: (email: String) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onClearMessages: () -> Unit,
    onDismiss: () -> Unit
) {
    val canDismiss = !isBusy && syncState.mode != SyncStatusMode.SYNCING
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || canDismiss }
    )
    val colors = CinemaTheme.colors

    ModalBottomSheet(
        onDismissRequest = { if (canDismiss) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.glassStrongFill,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet)
    ) {
        AccountAuthSheetContent(
            authUser = authUser,
            syncState = syncState,
            favoritesCount = favoritesCount,
            watchedCount = watchedCount,
            ratingsCount = ratingsCount,
            wishlistCount = wishlistCount,
            isBusy = isBusy,
            errorMessage = errorMessage,
            successMessage = successMessage,
            initialTabIndex = initialTabIndex,
            onRegister = onRegister,
            onSignIn = onSignIn,
            onSignInWithGoogle = onSignInWithGoogle,
            onSendPasswordReset = onSendPasswordReset,
            onUpdateDisplayName = onUpdateDisplayName,
            onSyncNow = onSyncNow,
            onSignOut = onSignOut,
            onClearMessages = onClearMessages,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 8.dp)
        )
    }
}

@Composable
fun AccountAuthSheetContent(
    authUser: AuthUser?,
    syncState: CloudSyncState,
    favoritesCount: Int,
    watchedCount: Int,
    ratingsCount: Int,
    wishlistCount: Int,
    isBusy: Boolean,
    errorMessage: String?,
    successMessage: String?,
    initialTabIndex: Int = 0,
    onRegister: (email: String, password: String, displayName: String) -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onSignInWithGoogle: () -> Unit = {},
    onSendPasswordReset: (email: String) -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onClearMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (authUser == null) {
            SignedOutAuthSection(
                isBusy = isBusy,
                errorMessage = errorMessage,
                successMessage = successMessage,
                initialTabIndex = initialTabIndex,
                onRegister = onRegister,
                onSignIn = onSignIn,
                onSignInWithGoogle = onSignInWithGoogle,
                onSendPasswordReset = onSendPasswordReset,
                onClearMessages = onClearMessages
            )
        } else {
            SignedInAccountSection(
                user = authUser,
                syncState = syncState,
                favoritesCount = favoritesCount,
                watchedCount = watchedCount,
                ratingsCount = ratingsCount,
                wishlistCount = wishlistCount,
                isBusy = isBusy,
                errorMessage = errorMessage,
                successMessage = successMessage,
                onUpdateDisplayName = onUpdateDisplayName,
                onSyncNow = onSyncNow,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun SignedOutAuthSection(
    isBusy: Boolean,
    errorMessage: String?,
    successMessage: String?,
    initialTabIndex: Int = 0,
    onRegister: (email: String, password: String, displayName: String) -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onSignInWithGoogle: () -> Unit = {},
    onSendPasswordReset: (email: String) -> Unit,
    onClearMessages: () -> Unit
) {
    val colors = CinemaTheme.colors
    var selectedTab by remember(initialTabIndex) {
        mutableStateOf(
            AuthSheetTab.entries.getOrElse(initialTabIndex) { AuthSheetTab.SIGN_IN }
        )
    }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Аккаунт Mauve",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
        Text(
            text = "Синхронизация избранного, истории, оценок и прогресса между устройствами",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }

    // Native iOS Segmented Switch
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceSecondaryButton)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        AuthSheetTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) colors.accent else colors.surfaceSecondaryButton)
                    .clickable {
                        selectedTab = tab
                        onClearMessages()
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) colors.onAccent else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // Inset Grouped Input Form
    TelegramGroupedSection {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.accent,
                unfocusedBorderColor = colors.cardBorder,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedLabelColor = colors.accent,
                unfocusedLabelColor = colors.textSecondary,
                cursorColor = colors.accent
            )

            if (selectedTab == AuthSheetTab.REGISTER) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        onClearMessages()
                    },
                    label = { Text("Имя") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    onClearMessages()
                },
                label = { Text("Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (selectedTab != AuthSheetTab.RESET) {
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        onClearMessages()
                    },
                    label = {
                        Text(
                            if (selectedTab == AuthSheetTab.REGISTER) "Пароль (от 6 символов)" else "Пароль"
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Показать пароль",
                                tint = colors.textSecondary
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (!errorMessage.isNullOrBlank()) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = colors.danger,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    if (!successMessage.isNullOrBlank()) {
        Text(
            text = successMessage,
            style = MaterialTheme.typography.bodySmall,
            color = colors.accent,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    if (isBusy) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                color = colors.accent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp)
            )
        }
    } else {
        val ctaLabel = when (selectedTab) {
            AuthSheetTab.SIGN_IN -> "Войти"
            AuthSheetTab.REGISTER -> "Создать аккаунт"
            AuthSheetTab.RESET -> "Отправить письмо для сброса"
        }
        MauvePrimaryButton(
            text = ctaLabel,
            onClick = {
                when (selectedTab) {
                    AuthSheetTab.SIGN_IN -> onSignIn(email, password)
                    AuthSheetTab.REGISTER -> onRegister(email, password, displayName)
                    AuthSheetTab.RESET -> onSendPasswordReset(email)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (selectedTab != AuthSheetTab.RESET) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    thickness = MauveTokens.DividerThickness,
                    color = colors.divider
                )
                Text(
                    text = "или",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    thickness = MauveTokens.DividerThickness,
                    color = colors.divider
                )
            }

            GoogleContinueButton(
                onClick = onSignInWithGoogle,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    Text(
        text = "Без входа все фильмы, оценки и прогресс сохраняются локально в офлайн-базе. При входе локальные данные автоматически объединятся с облаком (Firebase Spark).",
        style = MaterialTheme.typography.labelSmall,
        color = colors.textMuted,
        lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun SignedInAccountSection(
    user: AuthUser,
    syncState: CloudSyncState,
    favoritesCount: Int,
    watchedCount: Int,
    ratingsCount: Int,
    wishlistCount: Int,
    isBusy: Boolean,
    errorMessage: String?,
    successMessage: String?,
    onUpdateDisplayName: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = CinemaTheme.colors
    var isEditingName by remember { mutableStateOf(false) }
    var draftName by remember(user.displayName) { mutableStateOf(user.effectiveName) }

    // Profile Header Card
    TelegramGroupedSection {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                        .border(1.dp, colors.accent.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = user.initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = user.effectiveName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(thickness = MauveTokens.DividerThickness, color = colors.divider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AccountMetricPill(label = "Избранное", value = "$favoritesCount")
                AccountMetricPill(label = "Просмотр.", value = "$watchedCount")
                AccountMetricPill(label = "Оценок", value = "$ratingsCount")
                AccountMetricPill(label = "Желания", value = "$wishlistCount")
            }
        }
    }

    // Cloud Sync Inset Grouped Section
    val syncIcon = when (syncState.mode) {
        SyncStatusMode.SYNCED -> Icons.Rounded.CloudDone
        SyncStatusMode.SYNCING -> Icons.Rounded.CloudSync
        SyncStatusMode.OFFLINE_PENDING, SyncStatusMode.ERROR -> Icons.Rounded.CloudOff
        else -> Icons.Rounded.Sync
    }
    val syncStatusTitle = when (syncState.mode) {
        SyncStatusMode.SYNCED -> "Синхронизировано"
        SyncStatusMode.SYNCING -> "Синхронизация…"
        SyncStatusMode.OFFLINE_PENDING -> "Офлайн · ожидает (${syncState.pendingChangesCount})"
        SyncStatusMode.ERROR -> "Ошибка синхронизации"
        SyncStatusMode.IDLE -> "Готово к синхронизации"
        SyncStatusMode.GUEST_LOCAL -> "Локальный режим"
    }
    val syncSubtitle = remember(syncState) {
        when {
            !syncState.message.isNullOrBlank() -> syncState.message
            syncState.lastSyncedAtEpochMs > 0L -> {
                val time = DateTimeFormatter.ofPattern("HH:mm")
                    .withZone(ZoneId.systemDefault())
                    .format(Instant.ofEpochMilli(syncState.lastSyncedAtEpochMs))
                "Обновлено в $time · Firebase Spark"
            }
            else -> "Cloud Firestore · офлайн-кэш активен"
        }
    }

    val actionsEnabled = !isBusy && syncState.mode != SyncStatusMode.SYNCING

    TelegramGroupedSection(title = "Облачная синхронизация") {
        TelegramSettingsRow(
            icon = syncIcon,
            title = syncStatusTitle,
            subtitle = syncSubtitle,
            highlighted = syncState.mode == SyncStatusMode.SYNCED,
            onClick = { if (actionsEnabled) onSyncNow() },
            showDivider = true
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            MauveSecondaryButton(
                text = if (syncState.mode == SyncStatusMode.SYNCING) "Синхронизация…" else "Синхронизировать сейчас",
                leadingIcon = Icons.Rounded.Sync,
                enabled = actionsEnabled,
                onClick = onSyncNow,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (isEditingName) {
        TelegramGroupedSection(title = "Редактировать имя") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text("Имя профиля") },
                    enabled = actionsEnabled,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MauveSecondaryButton(
                        text = "Отмена",
                        enabled = actionsEnabled,
                        onClick = { isEditingName = false },
                        modifier = Modifier.weight(1f)
                    )
                    MauvePrimaryButton(
                        text = "Сохранить",
                        enabled = actionsEnabled && draftName.trim().isNotEmpty(),
                        onClick = {
                            onUpdateDisplayName(draftName)
                            isEditingName = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (!errorMessage.isNullOrBlank()) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = colors.danger,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    if (!successMessage.isNullOrBlank()) {
        Text(
            text = successMessage,
            style = MaterialTheme.typography.bodySmall,
            color = colors.accent,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    // Account Management Actions
    TelegramGroupedSection(title = "Управление аккаунтом") {
        TelegramSettingsRow(
            icon = Icons.Rounded.Edit,
            title = "Изменить имя профиля",
            onClick = { if (actionsEnabled) isEditingName = !isEditingName },
            showDivider = true
        )
        TelegramSettingsRow(
            icon = Icons.Rounded.SwitchAccount,
            title = "Сменить аккаунт",
            subtitle = "Выйти и войти под другим email",
            onClick = { if (actionsEnabled) onSignOut() },
            showDivider = true
        )
        TelegramSettingsRow(
            icon = Icons.AutoMirrored.Rounded.Logout,
            title = "Выйти из аккаунта",
            subtitle = "Вернуться в офлайн-режим",
            iconTint = colors.danger,
            onClick = { if (actionsEnabled) onSignOut() }
        )
    }

    if (isBusy) {
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun GoogleContinueButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(MauveTokens.RadiusButton)
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(colors.surfaceSecondaryButton)
            .border(1.dp, colors.cardBorder, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(colors.accentSoft)
                .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "G",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
        }
        Spacer(Modifier.size(10.dp))
        Text(
            text = "Продолжить с Google",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun AccountMetricPill(
    label: String,
    value: String
) {
    val colors = CinemaTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}

@Preview(name = "Mauve — Account Sign In", device = Devices.PHONE)
@Composable
private fun AccountAuthSignedOutPreview() {
    KinopoiskTheme(themePreset = AppThemePreset.MAUVE, accentColor = AppAccentColor.MAUVE) {
        Surface(color = CinemaTheme.colors.glassStrongFill) {
            AccountAuthSheetContent(
                authUser = null,
                syncState = CloudSyncState(),
                favoritesCount = 5,
                watchedCount = 12,
                ratingsCount = 7,
                wishlistCount = 8,
                isBusy = false,
                errorMessage = null,
                successMessage = null,
                onRegister = { _, _, _ -> },
                onSignIn = { _, _ -> },
                onSendPasswordReset = {},
                onUpdateDisplayName = {},
                onSyncNow = {},
                onSignOut = {},
                onClearMessages = {},
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(name = "Mauve — Account Signed In", device = Devices.PHONE)
@Composable
private fun AccountAuthSignedInPreview() {
    KinopoiskTheme(themePreset = AppThemePreset.MAUVE, accentColor = AppAccentColor.MAUVE) {
        Surface(color = CinemaTheme.colors.glassStrongFill) {
            AccountAuthSheetContent(
                authUser = AuthUser(uid = "u1", email = "alex@mauve.app", displayName = "Алексей"),
                syncState = CloudSyncState(
                    mode = SyncStatusMode.SYNCED,
                    pendingChangesCount = 0,
                    lastSyncedAtEpochMs = 1_767_000_000_000L
                ),
                favoritesCount = 6,
                watchedCount = 14,
                ratingsCount = 9,
                wishlistCount = 5,
                isBusy = false,
                errorMessage = null,
                successMessage = null,
                onRegister = { _, _, _ -> },
                onSignIn = { _, _ -> },
                onSendPasswordReset = {},
                onUpdateDisplayName = {},
                onSyncNow = {},
                onSignOut = {},
                onClearMessages = {},
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
