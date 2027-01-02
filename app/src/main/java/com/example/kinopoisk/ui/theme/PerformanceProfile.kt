package com.example.kinopoisk.ui.theme

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * User-selectable visual & battery performance profile (#37 / #91).
 */
enum class PerformanceProfile(
    val title: String,
    val subtitle: String
) {
    AUTO("Авто", "Учитывает заряд, нагрев и ОЗУ"),
    ECO("Эко", "Без зерна, снега и тяжёлых эффектов"),
    BALANCED("Баланс", "Облегчённый снег и быстрый рендер"),
    ULTRA("Ультра", "Полные эффекты, плёночное зерно и 60 FPS")
}

/**
 * Effective runtime tier resolved from [PerformanceProfile] + live device telemetry.
 */
enum class PerformanceTier {
    ECO,
    BALANCED,
    HIGH
}

val LocalPerformanceTier = compositionLocalOf { PerformanceTier.HIGH }

fun evaluateSystemPerformanceTier(context: Context): PerformanceTier {
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    if (powerManager?.isPowerSaveMode == true) return PerformanceTier.ECO
    if (activityManager?.isLowRamDevice == true) return PerformanceTier.ECO

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
        val thermal = runCatching { powerManager.currentThermalStatus }.getOrDefault(0)
        if (thermal >= PowerManager.THERMAL_STATUS_SEVERE) return PerformanceTier.ECO
        if (thermal >= PowerManager.THERMAL_STATUS_MODERATE) return PerformanceTier.BALANCED
    }

    val batteryIntent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    if (batteryIntent != null) {
        val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        if (level >= 0 && scale > 0) {
            val pct = (level * 100) / scale
            if (!isCharging && pct <= 20) return PerformanceTier.ECO
        }
    }

    // Budget / mid-range devices with <= 4 GB RAM or <= 4 cores default to BALANCED in AUTO mode
    val memInfo = ActivityManager.MemoryInfo()
    activityManager?.getMemoryInfo(memInfo)
    if (memInfo.totalMem in 1L..4_294_967_296L || Runtime.getRuntime().availableProcessors() <= 4) {
        return PerformanceTier.BALANCED
    }

    return PerformanceTier.HIGH
}

@Composable
fun rememberResolvedPerformanceTier(profile: PerformanceProfile): PerformanceTier {
    val context = LocalContext.current
    var systemTier by remember(context, profile) {
        mutableStateOf(
            if (profile == PerformanceProfile.AUTO) evaluateSystemPerformanceTier(context)
            else PerformanceTier.HIGH
        )
    }

    DisposableEffect(context, profile) {
        if (profile != PerformanceProfile.AUTO) {
            onDispose {}
        } else {
            systemTier = evaluateSystemPerformanceTier(context)
            val filter = IntentFilter().apply {
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    systemTier = evaluateSystemPerformanceTier(context)
                }
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("DEPRECATION")
                    context.registerReceiver(receiver, filter)
                }
            }
            onDispose {
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
    }

    return when (profile) {
        PerformanceProfile.ECO -> PerformanceTier.ECO
        PerformanceProfile.BALANCED -> PerformanceTier.BALANCED
        PerformanceProfile.ULTRA -> PerformanceTier.HIGH
        PerformanceProfile.AUTO -> systemTier
    }
}
