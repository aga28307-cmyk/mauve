package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.data.MovieCollection
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

private val CollectionEmojiChoices = listOf("🎬", "🚀", "🌙", "❤️", "🔥", "🎭", "🍿", "✨")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToCollectionSheet(
    movieTitle: String,
    kpId: String,
    collections: List<MovieCollection>,
    onToggleMembership: (collectionId: String) -> Unit,
    onCreateCollection: (name: String, emoji: String) -> Unit,
    onDeleteCollection: (collectionId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newName by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("🎬") }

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Коллекции",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Text(
                    text = movieTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (collections.isNotEmpty()) {
                TelegramGroupedSection(title = "Ваши папки") {
                    collections.forEachIndexed { idx, col ->
                        val inCol = kpId in col.kpIds
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleMembership(col.id) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(text = col.emoji, style = MaterialTheme.typography.titleMedium)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = col.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Фильмов: ${col.kpIds.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                if (inCol) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "В коллекции",
                                        tint = colors.accent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить папку",
                                    tint = colors.textMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { onDeleteCollection(col.id) }
                                )
                            }
                            if (idx < collections.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 48.dp)
                                        .height(0.6.dp)
                                        .background(colors.divider)
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Создать новую папку",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(CollectionEmojiChoices) { em ->
                    Surface(
                        onClick = { selectedEmoji = em },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedEmoji == em) colors.accentSoft else colors.surface,
                        border = BorderStroke(
                            1.dp,
                            if (selectedEmoji == em) colors.accent else colors.cardBorder
                        )
                    ) {
                        Text(
                            text = em,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    if (newName.isEmpty()) {
                        Text(
                            text = "Например: На выходные, Кино с друзьями...",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            MauvePrimaryButton(
                text = "Создать и добавить",
                leadingIcon = Icons.Rounded.CreateNewFolder,
                enabled = newName.isNotBlank(),
                onClick = {
                    onCreateCollection(newName.trim(), selectedEmoji)
                    newName = ""
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun CreateCollectionDialog(
    onCreate: (name: String, emoji: String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🎬") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.glassStrongFill,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = "Новая коллекция",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CollectionEmojiChoices) { em ->
                        Surface(
                            onClick = { emoji = em },
                            shape = RoundedCornerShape(9.dp),
                            color = if (emoji == em) colors.accentSoft else colors.surface,
                            border = BorderStroke(1.dp, if (emoji == em) colors.accent else colors.cardBorder)
                        ) {
                            Text(
                                text = em,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        if (name.isEmpty()) {
                            Text(
                                text = "Название папки...",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        BasicTextField(
                            value = name,
                            onValueChange = { name = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onCreate(name.trim(), emoji)
                    onDismiss()
                }
            ) {
                Text("Создать", color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = colors.textSecondary)
            }
        }
    )
}
