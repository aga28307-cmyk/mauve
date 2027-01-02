package com.example.kinopoisk.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppThemePreset
import com.example.kinopoisk.ui.theme.CinemaPalette
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.LocalPerformanceTier
import com.example.kinopoisk.ui.theme.MauveTokens
import com.example.kinopoisk.ui.theme.PerformanceTier
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val CachedGrainShader: BitmapShader by lazy {
    val size = 128
    val pixels = IntArray(size * size)
    var seed = 0x51A7F31D
    for (i in pixels.indices) {
        seed = seed * 1664525 + 1013904223
        val v = (seed ushr 24) and 0xFF
        // Subtle monochrome film grain pixel
        val alpha = if (v > 128) (v - 128) else (128 - v)
        val lum = if (v > 128) 255 else 0
        pixels[i] = (alpha shl 24) or (lum shl 16) or (lum shl 8) or lum
    }
    val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
}

/**
 * Unified Mauve screen backdrop: deep plum-black canvas (#0B070A), barely noticeable
 * dusty-rose top wash (#3B2632), and subtle ~2.8% film grain texture.
 */
@Composable
fun MauveBackdrop(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = CinemaTheme.colors
    val perfTier = LocalPerformanceTier.current
    val drawGrain = perfTier == PerformanceTier.HIGH

    val backdropModifier = if (drawGrain) {
        val grainPaint = remember(colors.isDark) {
            android.graphics.Paint().apply {
                shader = CachedGrainShader
                alpha = (255 * if (colors.isDark) MauveTokens.GrainOpacity else 0.016f).toInt()
            }
        }
        modifier
            .fillMaxSize()
            .background(colors.canvas)
            .drawBehind {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, grainPaint)
                }
            }
    } else {
        modifier
            .fillMaxSize()
            .background(colors.canvas)
    }

    Box(
        modifier = backdropModifier,
        contentAlignment = contentAlignment
    ) {
        // Subtle top dusty-rose atmospheric wash (omitted in ECO mode for minimal overdraw)
        if (perfTier != PerformanceTier.ECO) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .align(Alignment.TopCenter)
                    .background(colors.ambientTopBrush)
            )
        }

        content()
    }
}

/**
 * Native iOS Tinted Dark card / surface: rgba(30,22,27,0.72), 16.dp radius, 1.dp hairline border.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(MauveTokens.RadiusCard),
    containerColor: Color = CinemaTheme.colors.surface,
    borderBrush: Brush = SolidColor(CinemaTheme.colors.cardBorder),
    borderWidth: Dp = MauveTokens.BorderHairline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderBrush)
        ) {
            Column(content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(borderWidth, borderBrush)
        ) {
            Column(content = content)
        }
    }
}

/**
 * Flat primary Mauve CTA button: full-width friendly, 14.dp radius, solid #C9A6B6 with #140E12 text.
 */
@Composable
fun MauvePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    height: Dp = 50.dp
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(MauveTokens.RadiusButton)
    val bg = if (enabled) colors.accent else colors.surfaceSecondaryButton
    val fg = if (enabled) colors.onAccent else colors.textMuted

    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bg)
            .then(
                if (!enabled) Modifier.border(1.dp, colors.cardBorder, shape) else Modifier
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Flat secondary Mauve dark-glass button: #2A1D24, 14.dp radius, thin light border.
 */
@Composable
fun MauveSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    leadingIcon: ImageVector? = null,
    height: Dp = 44.dp
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(MauveTokens.RadiusButton)
    val bg = if (active) colors.accentSoft else colors.surfaceSecondaryButton
    val borderColor = if (active) colors.accent.copy(alpha = 0.45f) else colors.secondaryBorder
    val fg = when {
        !enabled -> colors.textMuted
        active -> colors.accent
        else -> colors.textPrimary
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.height(height)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(17.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Quiet monochrome iOS toolbar icon button.
 */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    tint: Color = CinemaTheme.colors.textPrimary,
    highlighted: Boolean = false
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (highlighted) colors.accentSoft else colors.surfaceSecondaryButton,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
        ),
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (highlighted) colors.accent else tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Native iOS Inset Grouped section block: subtle secondary title above,
 * 16.dp translucent dark container with 1.dp hairline border.
 */
@Composable
fun TelegramGroupedSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CinemaTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        LiquidGlassCard(
            shape = RoundedCornerShape(MauveTokens.RadiusCard),
            containerColor = colors.surface,
            borderBrush = SolidColor(colors.cardBorder),
            modifier = Modifier.fillMaxWidth(),
            content = content
        )
    }
}

/**
 * Native iOS Inset Grouped selectable row with a single native checkmark on the right
 * (no duplicated selection icons or heavy borders) and text-aligned inset divider.
 */
@Composable
fun MauveInsetOptionRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = false
) {
    val colors = CinemaTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(
                    horizontal = MauveTokens.RowHorizontalPadding,
                    vertical = MauveTokens.RowVerticalPadding
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Выбрано",
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = MauveTokens.InsetDividerStartTextOnly),
                thickness = MauveTokens.DividerThickness,
                color = colors.divider
            )
        }
    }
}

/**
 * Native iOS Inset Grouped navigation/action row with monochrome icon, clean text,
 * optional trailing secondary label, chevron, and text-edge inset divider.
 */
@Composable
fun TelegramSettingsRow(
    icon: ImageVector,
    title: String,
    iconTint: Color = CinemaTheme.colors.accent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    highlighted: Boolean = false,
    showDivider: Boolean = false
) {
    val colors = CinemaTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (highlighted) colors.accentSoft else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(
                    horizontal = MauveTokens.RowHorizontalPadding,
                    vertical = 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) colors.accent else iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (highlighted) colors.accent else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!trailingText.isNullOrBlank()) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }

        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = MauveTokens.InsetDividerStartWithIcon),
                thickness = MauveTokens.DividerThickness,
                color = colors.divider
            )
        }
    }
}

/**
 * Calm flat circular accent swatch with subtle selection ring.
 */
@Composable
fun AccentColorOrb(
    option: AppAccentColor,
    selected: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 30.dp
) {
    val primary = option.primary(isDarkTheme)
    val checkTint = option.onAccent(isDarkTheme)

    Box(
        modifier = modifier
            .size(orbSize + 8.dp)
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.border(1.5.dp, primary, CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(3.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(orbSize)
                .clip(CircleShape)
                .background(primary),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = option.title,
                    tint = checkTint,
                    modifier = Modifier.size(orbSize * 0.50f)
                )
            }
        }
    }
}

/**
 * Monochrome Mauve swipe panel tones harmonious with every theme preset (zero neon).
 */
object MauveSwipeTones {
    fun primaryBg(colors: CinemaPalette): Color =
        if (colors.isDark) Color(0xFF3B2B34) else Color(0xFFEBE2E7)

    fun primaryFg(colors: CinemaPalette): Color = colors.accent

    fun secondaryBg(colors: CinemaPalette): Color =
        if (colors.isDark) Color(0xFF523946) else Color(0xFFDFD0D8)

    fun secondaryFg(colors: CinemaPalette): Color =
        if (colors.isDark) Color(0xFFF2E9EE) else Color(0xFF2B1C24)

    fun accentBg(colors: CinemaPalette): Color = colors.accent

    fun accentFg(colors: CinemaPalette): Color = colors.onAccent

    fun destructiveBg(colors: CinemaPalette): Color =
        if (colors.isDark) Color(0xFF6F3645) else Color(0xFFC26D7E)

    fun destructiveFg(colors: CinemaPalette): Color =
        if (colors.isDark) Color(0xFFFDF4F6) else Color(0xFFFFFFFF)

    fun opaqueRowSurface(colors: CinemaPalette): Color {
        if (colors.backgroundTint != com.example.kinopoisk.ui.theme.AppBackgroundTint.THEME_DEFAULT) {
            return if (colors.isDark) {
                androidx.compose.ui.graphics.lerp(colors.canvas, colors.canvasAmbientTop, 0.28f)
            } else {
                Color(0xFFFDFBFC)
            }
        }
        return when (colors.preset) {
            AppThemePreset.MAUVE -> Color(0xFF1A1317)
            AppThemePreset.OBSIDIAN_GLASS -> Color(0xFF15151A)
            AppThemePreset.TELEGRAM_NIGHT -> Color(0xFF161F29)
            AppThemePreset.AMOLED_PURE -> Color(0xFF100D0F)
            AppThemePreset.LIGHT_GLASS -> Color(0xFFFDFBFC)
            AppThemePreset.MIDNIGHT_FOREST -> Color(0xFF101D17)
            AppThemePreset.VELVET_PLUM -> Color(0xFF1E0F17)
            AppThemePreset.COFFEE_ESPRESSO -> Color(0xFF1B130F)
            AppThemePreset.NORDIC_FROST -> Color(0xFF111C27)
            AppThemePreset.WARM_PAPER -> Color(0xFFFFFCF7)
            AppThemePreset.ROSE_QUARTZ_LIGHT -> Color(0xFFFFFFFF)
        }
    }
}

/**
 * Single action tile revealed when swiping a movie row (Telegram iOS style).
 */
data class TelegramSwipeAction(
    val label: String,
    val icon: ImageVector,
    val backgroundColor: Color,
    val contentColor: Color,
    val onClick: () -> Unit
)

/**
 * Coordinates open swipe rows in a list so opening one row automatically closes the previous row,
 * matching native Telegram iOS chat list behavior.
 */
@Stable
class TelegramSwipeGroupState {
    var openItemKey by mutableStateOf<Any?>(null)
}

@Composable
fun rememberTelegramSwipeGroupState(): TelegramSwipeGroupState =
    remember { TelegramSwipeGroupState() }

/**
 * Native iOS / Telegram chat-style horizontal swipe row:
 * - Swipe right (→): reveals quick primary action, haptic-ticks past threshold, triggers and springs back.
 * - Swipe left (←): smoothly opens stacked action buttons (e.g., Смотреть | Лайк | Удалить).
 * - Deep full swipe left (←←): expands the last destructive action to fill the tray and triggers on release.
 * - Vertical scrolling in LazyColumn remains completely unaffected via horizontal-only draggable gesture.
 */
@Composable
fun MauveTelegramSwipeRow(
    itemKey: Any,
    trailingActions: List<TelegramSwipeAction>,
    modifier: Modifier = Modifier,
    leadingAction: TelegramSwipeAction? = null,
    groupState: TelegramSwipeGroupState? = null,
    enableFullSwipeTrailing: Boolean = true,
    initialRevealTrailing: Boolean = false,
    showDivider: Boolean = false,
    dividerStartPadding: Dp = 66.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = CinemaTheme.colors
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val actionButtonWidthDp = 74.dp
    val drawerWidthPx = with(density) { (actionButtonWidthDp * trailingActions.size).toPx() }
    val leadingTriggerPx = with(density) { 74.dp.toPx() }
    val leadingMaxPx = with(density) { 108.dp.toPx() }
    val deepSwipeTriggerPx = if (enableFullSwipeTrailing && trailingActions.isNotEmpty()) {
        drawerWidthPx + with(density) { 64.dp.toPx() }
    } else {
        Float.MAX_VALUE
    }
    val trailingMaxPx = if (enableFullSwipeTrailing && trailingActions.isNotEmpty()) {
        drawerWidthPx + with(density) { 112.dp.toPx() }
    } else {
        drawerWidthPx + with(density) { 20.dp.toPx() }
    }

    val initialOffsetPx = if (initialRevealTrailing && drawerWidthPx > 0f) -drawerWidthPx else 0f
    val offsetX = remember(itemKey) { Animatable(initialOffsetPx) }
    var leadingHapticFired by remember(itemKey) { mutableStateOf(false) }
    var deepHapticFired by remember(itemKey) { mutableStateOf(false) }

    val latestLeadingAction by rememberUpdatedState(leadingAction)
    val latestTrailingActions by rememberUpdatedState(trailingActions)
    val latestEnableFullSwipe by rememberUpdatedState(enableFullSwipeTrailing)
    val latestGroupState by rememberUpdatedState(groupState)
    val latestItemKey by rememberUpdatedState(itemKey)
    val latestDrawerWidthPx by rememberUpdatedState(drawerWidthPx)
    val latestLeadingTriggerPx by rememberUpdatedState(leadingTriggerPx)
    val latestLeadingMaxPx by rememberUpdatedState(leadingMaxPx)
    val latestDeepSwipeTriggerPx by rememberUpdatedState(deepSwipeTriggerPx)
    val latestTrailingMaxPx by rememberUpdatedState(trailingMaxPx)

    LaunchedEffect(drawerWidthPx) {
        if (offsetX.value < -drawerWidthPx && !offsetX.isRunning) {
            offsetX.snapTo(-drawerWidthPx)
        }
    }

    LaunchedEffect(groupState?.openItemKey) {
        if (groupState != null && groupState.openItemKey != itemKey && offsetX.value != 0f) {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
            )
        }
    }

    fun closeRow() {
        val gs = latestGroupState
        if (gs?.openItemKey == latestItemKey) {
            gs.openItemKey = null
        }
        scope.launch {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
            )
        }
    }

    val draggableState = rememberDraggableState { delta ->
        val gs = latestGroupState
        val key = latestItemKey
        val lead = latestLeadingAction
        val trail = latestTrailingActions
        val leadTrigger = latestLeadingTriggerPx
        val leadMax = latestLeadingMaxPx
        val deepTrigger = latestDeepSwipeTriggerPx
        val trailMax = latestTrailingMaxPx
        val fullSwipe = latestEnableFullSwipe

        if (gs != null && gs.openItemKey != key && abs(delta) > 0.5f) {
            gs.openItemKey = key
        }
        val proposed = offsetX.value + delta
        val clamped = when {
            proposed > 0f -> {
                if (lead == null) {
                    0f
                } else if (proposed > leadTrigger) {
                    (leadTrigger + (proposed - leadTrigger) * 0.42f)
                        .coerceAtMost(leadMax)
                } else {
                    proposed
                }
            }

            proposed < 0f -> {
                if (trail.isEmpty()) {
                    0f
                } else {
                    proposed.coerceAtLeast(-trailMax)
                }
            }

            else -> 0f
        }

        if (lead != null) {
            if (clamped >= leadTrigger && !leadingHapticFired) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                leadingHapticFired = true
            } else if (clamped < leadTrigger * 0.85f) {
                leadingHapticFired = false
            }
        }

        if (fullSwipe && trail.isNotEmpty()) {
            if (clamped <= -deepTrigger && !deepHapticFired) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                deepHapticFired = true
            } else if (clamped > -deepTrigger * 0.88f) {
                deepHapticFired = false
            }
        }

        scope.launch {
            offsetX.snapTo(clamped)
        }
    }

    val isSwiped by remember {
        derivedStateOf { abs(offsetX.value) > 0.5f }
    }
    val isLeadingReady by remember(leadingAction, leadingTriggerPx) {
        derivedStateOf { leadingAction != null && offsetX.value >= leadingTriggerPx }
    }
    val isDeepTrailingReady by remember(trailingActions, enableFullSwipeTrailing, deepSwipeTriggerPx) {
        derivedStateOf {
            enableFullSwipeTrailing &&
                trailingActions.isNotEmpty() &&
                (-offsetX.value) >= deepSwipeTriggerPx
        }
    }
    val currentOffset = offsetX.value

    val leadingScale by animateFloatAsState(
        targetValue = if (isLeadingReady) 1.16f else 0.96f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "swipe_leading_scale"
    )
    val deepScale by animateFloatAsState(
        targetValue = if (isDeepTrailingReady) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "swipe_deep_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clipToBounds()
    ) {
        // Left swipe-right background (quick action)
        if (currentOffset > 1f && leadingAction != null) {
            val revealWidthDp = with(density) { currentOffset.toDp().coerceAtLeast(1.dp) }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(revealWidthDp)
                    .background(leadingAction.backgroundColor),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .graphicsLayer {
                            scaleX = leadingScale
                            scaleY = leadingScale
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = leadingAction.icon,
                        contentDescription = leadingAction.label,
                        tint = leadingAction.contentColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = leadingAction.label,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = leadingAction.contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Right swipe-left background (Telegram multi-button tray + deep destructive takeover)
        if (currentOffset < -1f && trailingActions.isNotEmpty()) {
            val revealWidthDp = with(density) { (-currentOffset).toDp().coerceAtLeast(1.dp) }
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(revealWidthDp)
            ) {
                if (isDeepTrailingReady) {
                    val destructive = trailingActions.last()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(destructive.backgroundColor)
                            .clickable {
                                closeRow()
                                destructive.onClick()
                            },
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(end = 22.dp)
                                .graphicsLayer {
                                    scaleX = deepScale
                                    scaleY = deepScale
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = destructive.icon,
                                contentDescription = destructive.label,
                                tint = destructive.contentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = destructive.label,
                                fontSize = 10.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = destructive.contentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    trailingActions.forEach { action ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(action.backgroundColor)
                                .clickable {
                                    closeRow()
                                    action.onClick()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.label,
                                    tint = action.contentColor,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = action.label,
                                    fontSize = 10.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = action.contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Foreground sliding movie row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(if (isSwiped) MauveSwipeTones.opaqueRowSurface(colors) else Color.Transparent)
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    onDragStopped = { velocity ->
                        leadingHapticFired = false
                        deepHapticFired = false
                        val value = offsetX.value
                        val lead = latestLeadingAction
                        val trail = latestTrailingActions
                        val fullSwipe = latestEnableFullSwipe
                        val gs = latestGroupState
                        val key = latestItemKey
                        val leadTrigger = latestLeadingTriggerPx
                        val deepTrigger = latestDeepSwipeTriggerPx
                        val drawerW = latestDrawerWidthPx

                        when {
                            lead != null &&
                                (value >= leadTrigger || (value > 22f && velocity > 900f)) -> {
                                lead.onClick()
                                if (gs?.openItemKey == key) {
                                    gs.openItemKey = null
                                }
                                scope.launch {
                                    offsetX.animateTo(
                                        0f,
                                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                                    )
                                }
                            }

                            fullSwipe &&
                                trail.isNotEmpty() &&
                                value <= -deepTrigger -> {
                                // Trigger immediately before animation so list recomposition/disposal never drops it
                                if (gs?.openItemKey == key) {
                                    gs.openItemKey = null
                                }
                                trail.last().onClick()
                                scope.launch {
                                    offsetX.animateTo(
                                        0f,
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
                                    )
                                }
                            }

                            trail.isNotEmpty() &&
                                (value <= -(drawerW * 0.36f) || (value < -16f && velocity < -650f)) -> {
                                gs?.openItemKey = key
                                scope.launch {
                                    offsetX.animateTo(
                                        -drawerW,
                                        animationSpec = spring(dampingRatio = 0.80f, stiffness = 460f)
                                    )
                                }
                            }

                            else -> {
                                if (gs?.openItemKey == key) {
                                    gs.openItemKey = null
                                }
                                scope.launch {
                                    offsetX.animateTo(
                                        0f,
                                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 460f)
                                    )
                                }
                            }
                        }
                    }
                )
                .then(
                    if (onClick != null) {
                        Modifier.clickable {
                            if (offsetX.value < -4f) {
                                closeRow()
                            } else {
                                if (groupState != null && groupState.openItemKey != null) {
                                    groupState.openItemKey = null
                                }
                                onClick()
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        ) {
            content()
            if (showDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = dividerStartPadding),
                    thickness = MauveTokens.DividerThickness,
                    color = colors.divider
                )
            }
        }
    }
}

/**
 * Compact native iOS segmented control (e.g., Список | Сетка).
 */
@Composable
fun MauveSegmentedSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val outerShape = RoundedCornerShape(11.dp)
    val pillShape = RoundedCornerShape(8.dp)

    Row(
        modifier = modifier
            .clip(outerShape)
            .background(colors.surfaceSecondaryButton)
            .border(1.dp, colors.cardBorder, outerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(if (selected) colors.accent else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) colors.onAccent else colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}
