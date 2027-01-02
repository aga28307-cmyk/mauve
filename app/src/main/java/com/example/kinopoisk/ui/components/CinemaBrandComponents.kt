package com.example.kinopoisk.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.LocalPerformanceTier
import com.example.kinopoisk.ui.theme.PerformanceTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient composition local so all Mauve brand marks and seasonal decorations respond automatically
 * when Winter / New Year mode is toggled.
 */
val LocalWinterModeEnabled = compositionLocalOf { false }

/**
 * Compact Mauve brand mark rendering the sculptural interwoven ribbon "M"
 * inside a subtle tinted squircle using the unified monochrome accent.
 */
@Composable
fun KinoLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    @Suppress("UNUSED_PARAMETER")
    isCinemaMirrorActive: Boolean = false
) {
    val colors = CinemaTheme.colors
    val cornerRadius = size * 0.28f

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        val backRibbonColor = colors.accent.copy(alpha = if (colors.isDark) 0.42f else 0.48f)
        val frontRibbonColor = colors.accent

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(colors.surfaceSecondaryButton)
                .border(1.dp, colors.cardBorder, RoundedCornerShape(cornerRadius))
                .drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    fun px(x: Float) = x / 108f * w
                    fun py(y: Float) = y / 108f * h

                    // Back / left plum ribbon
                    val backRibbon = Path().apply {
                        moveTo(px(22f), py(76f))
                        lineTo(px(22f), py(48f))
                        cubicTo(px(22f), py(32f), px(32f), py(24f), px(43f), py(24f))
                        cubicTo(px(52f), py(24f), px(57f), py(30f), px(62f), py(40f))
                        lineTo(px(76f), py(70f))
                        cubicTo(px(78f), py(75f), px(75f), py(79f), px(70f), py(79f))
                        cubicTo(px(66f), py(79f), px(63f), py(77f), px(61f), py(73f))
                        lineTo(px(49f), py(46f))
                        cubicTo(px(47f), py(41f), px(44f), py(39f), px(41f), py(39f))
                        cubicTo(px(36f), py(39f), px(34f), py(43f), px(34f), py(49f))
                        lineTo(px(34f), py(75f))
                        cubicTo(px(34f), py(78f), px(32f), py(79f), px(28f), py(79f))
                        lineTo(px(25f), py(79f))
                        cubicTo(px(23f), py(79f), px(22f), py(78f), px(22f), py(76f))
                        close()
                    }

                    // Front / right dusty-rose ribbon
                    val frontRibbon = Path().apply {
                        moveTo(px(29f), py(79f))
                        cubicTo(px(33f), py(79f), px(36f), py(77f), px(38f), py(73f))
                        lineTo(px(52f), py(45f))
                        cubicTo(px(55f), py(38f), px(61f), py(38f), px(65f), py(39f))
                        cubicTo(px(70f), py(40f), px(74f), py(44f), px(74f), py(50f))
                        lineTo(px(74f), py(74f))
                        cubicTo(px(74f), py(77f), px(76f), py(79f), px(79f), py(79f))
                        lineTo(px(82f), py(79f))
                        cubicTo(px(85f), py(79f), px(86f), py(77f), px(86f), py(74f))
                        lineTo(px(86f), py(49f))
                        cubicTo(px(86f), py(33f), px(76f), py(24f), px(64f), py(24f))
                        cubicTo(px(55f), py(24f), px(49f), py(30f), px(44f), py(40f))
                        lineTo(px(30f), py(68f))
                        cubicTo(px(28f), py(73f), px(26f), py(76f), px(23f), py(77f))
                        cubicTo(px(25f), py(78.5f), px(27f), py(79f), px(29f), py(79f))
                        close()
                    }

                    onDrawBehind {
                        drawPath(path = backRibbon, color = backRibbonColor)
                        drawPath(path = frontRibbon, color = frontRibbonColor)
                    }
                }
        )
    }
}

/**
 * Sculptural New Year Christmas tree ("ёлочка") in frosted spruce tones with pearlescent snow dust,
 * tiny Mauve dusty-rose & champagne ornaments, and a warm 4-point star at the apex.
 */
@Composable
fun WinterChristmasTree(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    val isDark = CinemaTheme.colors.isDark
    val spruceTop = if (isDark) Color(0xFF4F7A66) else Color(0xFF3E6A56)
    val spruceBottom = if (isDark) Color(0xFF2B4B3E) else Color(0xFF28473A)
    val snowDust = if (isDark) Color(0xCCF7EFF3) else Color(0xDDFFFFFF)
    val ornamentMauve = Color(0xFFC9A6B6)
    val ornamentChampagne = Color(0xFFE6C99E)
    val starColor = Color(0xFFF3DFC1)
    val trunkColor = Color(0xFF6B4D46)

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                fun x(v: Float) = v * w
                fun y(v: Float) = v * h

                val trunkTopLeft = Offset(x(0.42f), y(0.80f))
                val trunkSize = Size(w * 0.16f, h * 0.14f)
                val trunkRadius = CornerRadius(w * 0.04f, w * 0.04f)

                val spruceBrush = Brush.verticalGradient(
                    colors = listOf(spruceTop, spruceBottom),
                    startY = y(0.16f),
                    endY = y(0.84f)
                )

                val tierBottom = Path().apply {
                    moveTo(x(0.50f), y(0.46f))
                    lineTo(x(0.88f), y(0.79f))
                    quadraticTo(x(0.90f), y(0.83f), x(0.84f), y(0.83f))
                    lineTo(x(0.16f), y(0.83f))
                    quadraticTo(x(0.10f), y(0.83f), x(0.12f), y(0.79f))
                    close()
                }
                val tierMiddle = Path().apply {
                    moveTo(x(0.50f), y(0.30f))
                    lineTo(x(0.79f), y(0.58f))
                    quadraticTo(x(0.81f), y(0.62f), x(0.75f), y(0.62f))
                    lineTo(x(0.25f), y(0.62f))
                    quadraticTo(x(0.19f), y(0.62f), x(0.21f), y(0.58f))
                    close()
                }
                val tierTop = Path().apply {
                    moveTo(x(0.50f), y(0.16f))
                    lineTo(x(0.70f), y(0.39f))
                    quadraticTo(x(0.72f), y(0.43f), x(0.66f), y(0.43f))
                    lineTo(x(0.34f), y(0.43f))
                    quadraticTo(x(0.28f), y(0.43f), x(0.30f), y(0.39f))
                    close()
                }
                val starPath = Path().apply {
                    moveTo(x(0.50f), y(0.04f))
                    quadraticTo(x(0.52f), y(0.13f), x(0.61f), y(0.15f))
                    quadraticTo(x(0.52f), y(0.17f), x(0.50f), y(0.25f))
                    quadraticTo(x(0.48f), y(0.17f), x(0.39f), y(0.15f))
                    quadraticTo(x(0.48f), y(0.13f), x(0.50f), y(0.04f))
                    close()
                }

                val snowStroke = (w * 0.045f).coerceAtLeast(1f)
                val s1a = Offset(x(0.36f), y(0.415f)); val s1b = Offset(x(0.46f), y(0.415f))
                val s2a = Offset(x(0.58f), y(0.415f)); val s2b = Offset(x(0.65f), y(0.415f))
                val s3a = Offset(x(0.26f), y(0.605f)); val s3b = Offset(x(0.39f), y(0.605f))
                val s4a = Offset(x(0.61f), y(0.605f)); val s4b = Offset(x(0.73f), y(0.605f))
                val s5a = Offset(x(0.18f), y(0.812f)); val s5b = Offset(x(0.33f), y(0.812f))
                val s6a = Offset(x(0.66f), y(0.812f)); val s6b = Offset(x(0.81f), y(0.812f))

                val o1 = Offset(x(0.45f), y(0.52f)); val r1 = w * 0.055f
                val o2 = Offset(x(0.60f), y(0.70f)); val r2 = w * 0.050f
                val o3 = Offset(x(0.36f), y(0.72f))

                onDrawBehind {
                    drawRoundRect(color = trunkColor, topLeft = trunkTopLeft, size = trunkSize, cornerRadius = trunkRadius)
                    drawPath(path = tierBottom, brush = spruceBrush)
                    drawPath(path = tierMiddle, brush = spruceBrush)
                    drawPath(path = tierTop, brush = spruceBrush)

                    drawLine(snowDust, s1a, s1b, strokeWidth = snowStroke, cap = StrokeCap.Round)
                    drawLine(snowDust, s2a, s2b, strokeWidth = snowStroke, cap = StrokeCap.Round)
                    drawLine(snowDust, s3a, s3b, strokeWidth = snowStroke, cap = StrokeCap.Round)
                    drawLine(snowDust, s4a, s4b, strokeWidth = snowStroke, cap = StrokeCap.Round)
                    drawLine(snowDust, s5a, s5b, strokeWidth = snowStroke, cap = StrokeCap.Round)
                    drawLine(snowDust, s6a, s6b, strokeWidth = snowStroke, cap = StrokeCap.Round)

                    drawCircle(color = ornamentMauve, radius = r1, center = o1)
                    drawCircle(color = ornamentChampagne, radius = r2, center = o2)
                    drawCircle(color = ornamentMauve, radius = r2, center = o3)

                    drawPath(path = starPath, color = starColor)
                }
            }
    )
}

private data class SnowflakeParticle(
    val xFraction: Float,
    val yPhase: Float,
    val radiusDp: Float,
    val fallSpeed: Float,
    val swayAmpDp: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val alpha: Float,
    val crystalline: Boolean
)

private class CachedSnowflake(
    val xBase: Float,
    val yPhase: Float,
    val fallSpeed: Float,
    val radiusPx: Float,
    val haloRadiusPx: Float,
    val swayAmpPx: Float,
    val swayFreq: Float,
    val swayPhase: Float,
    val color: Color,
    val haloColor: Color,
    val crystalStrokePx: Float,
    val crystalline: Boolean,
    val hasHalo: Boolean
)

private val DefaultSnowflakes: List<SnowflakeParticle> = run {
    var seed = 0x20261229L
    fun nextFloat(): Float {
        seed = (seed * 6364136223846793005L + 1442695040888963407L)
        return ((seed ushr 40).toInt() and 0xFFFFFF) / 16777216f
    }

    List(56) { index ->
        val depth = when {
            index < 24 -> 0 // far small flakes
            index < 46 -> 1 // mid drifting flakes
            else -> 2       // near soft hero flakes
        }
        SnowflakeParticle(
            xFraction = nextFloat(),
            yPhase = nextFloat(),
            radiusDp = when (depth) {
                0 -> 1.1f + nextFloat() * 0.9f
                1 -> 2.0f + nextFloat() * 1.2f
                else -> 3.1f + nextFloat() * 1.5f
            },
            fallSpeed = when (depth) {
                0 -> 0.022f + nextFloat() * 0.015f
                1 -> 0.036f + nextFloat() * 0.022f
                else -> 0.052f + nextFloat() * 0.026f
            },
            swayAmpDp = when (depth) {
                0 -> 6f + nextFloat() * 8f
                1 -> 12f + nextFloat() * 12f
                else -> 16f + nextFloat() * 14f
            },
            swayFreq = 0.55f + nextFloat() * 0.85f,
            swayPhase = nextFloat() * (2f * PI.toFloat()),
            alpha = when (depth) {
                0 -> 0.24f + nextFloat() * 0.16f
                1 -> 0.42f + nextFloat() * 0.24f
                else -> 0.62f + nextFloat() * 0.24f
            },
            crystalline = depth == 2 && index % 2 == 0
        )
    }
}

/**
 * 60 FPS lifecycle-aware snowfall overlay that renders everywhere in the UI
 * EXCEPT inside the video player, with zero touch interception and zero
 * per-frame allocations (state read occurs strictly in the Draw phase).
 */
@Composable
fun WinterSnowfallOverlay(
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val perfTier = LocalPerformanceTier.current
    // In Eco mode skip continuous frame-loop snowfall (keep static festive Christmas tree only)
    if (perfTier == PerformanceTier.ECO) return

    val isDark = CinemaTheme.colors.isDark
    val isPreview = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isBalanced = perfTier == PerformanceTier.BALANCED

    val elapsedSeconds = remember { mutableFloatStateOf(if (isPreview) 4.2f else 0f) }

    LaunchedEffect(enabled, isPreview, lifecycleOwner, isBalanced) {
        if (isPreview) return@LaunchedEffect
        val minStepNanos = if (isBalanced) 32_000_000L else 0L // ~30 FPS in Balanced, 60 FPS in High
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = frameNanos
                    } else {
                        val delta = frameNanos - lastNanos
                        if (delta >= minStepNanos) {
                            elapsedSeconds.floatValue += delta / 1_000_000_000f
                            lastNanos = frameNanos
                        }
                    }
                }
            }
        }
    }

    val baseFlakeColor = if (isDark) Color(0xFFF7EFF3) else Color(0xFF8B6F7F)
    val particleStride = if (isBalanced) 2 else 1

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val haloThresholdPx = 2.6.dp.toPx()
                val cached = ArrayList<CachedSnowflake>(DefaultSnowflakes.size / particleStride + 1)
                var i = 0
                while (i < DefaultSnowflakes.size) {
                    val flake = DefaultSnowflakes[i]
                    val r = flake.radiusDp.dp.toPx()
                    cached.add(
                        CachedSnowflake(
                            xBase = flake.xFraction * w,
                            yPhase = flake.yPhase,
                            fallSpeed = flake.fallSpeed,
                            radiusPx = r,
                            haloRadiusPx = r * 1.85f,
                            swayAmpPx = flake.swayAmpDp.dp.toPx(),
                            swayFreq = flake.swayFreq,
                            swayPhase = flake.swayPhase,
                            color = baseFlakeColor.copy(alpha = flake.alpha),
                            haloColor = baseFlakeColor.copy(alpha = flake.alpha * 0.24f),
                            crystalStrokePx = (r * 0.34f).coerceAtLeast(1f),
                            crystalline = flake.crystalline && !isBalanced,
                            hasHalo = r >= haloThresholdPx && !isBalanced
                        )
                    )
                    i += particleStride
                }

                onDrawBehind {
                    if (w <= 0f || h <= 0f) return@onDrawBehind
                    val t = elapsedSeconds.floatValue
                    val thirdTurn = PI.toFloat() / 3f

                    for (i in cached.indices) {
                        val flake = cached[i]
                        val yFrac = (flake.yPhase + t * flake.fallSpeed) % 1.08f - 0.04f
                        val y = yFrac * h
                        val swayPx = sin(t * flake.swayFreq + flake.swayPhase) * flake.swayAmpPx
                        val x = (flake.xBase + swayPx + w) % w

                        if (flake.hasHalo) {
                            drawCircle(
                                color = flake.haloColor,
                                radius = flake.haloRadiusPx,
                                center = Offset(x, y)
                            )
                        }

                        if (flake.crystalline) {
                            val rot = t * 0.35f + flake.swayPhase
                            val armLen = flake.radiusPx * 1.25f
                            for (arm in 0 until 3) {
                                val angle = rot + arm * thirdTurn
                                val dx = cos(angle) * armLen
                                val dy = sin(angle) * armLen
                                drawLine(
                                    color = flake.color,
                                    start = Offset(x - dx, y - dy),
                                    end = Offset(x + dx, y + dy),
                                    strokeWidth = flake.crystalStrokePx,
                                    cap = StrokeCap.Round
                                )
                            }
                        } else {
                            drawCircle(
                                color = flake.color,
                                radius = flake.radiusPx,
                                center = Offset(x, y)
                            )
                        }
                    }
                }
            }
    )
}

@Composable
fun LiveStatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 6.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}
