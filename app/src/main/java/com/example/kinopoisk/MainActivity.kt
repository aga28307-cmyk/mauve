package com.example.kinopoisk

import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.kinopoisk.ui.KinopoiskApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface IncomingMediaAction {
    data class WatchKpId(val kpId: String) : IncomingMediaAction
    data class OpenDetailKpId(val kpId: String) : IncomingMediaAction
    data class SearchQuery(val query: String) : IncomingMediaAction
}

object IncomingMediaIntentBus {
    private val _pending = MutableStateFlow<IncomingMediaAction?>(null)
    val pending: StateFlow<IncomingMediaAction?> = _pending.asStateFlow()

    fun emit(action: IncomingMediaAction) {
        _pending.value = action
    }

    fun consume() {
        _pending.value = null
    }
}

class MainActivity : ComponentActivity() {

    var isImmersiveFullscreen: Boolean = false
        private set

    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }

        handleIncomingIntent(intent)
        updatePipParams(autoEnter = false)

        setContent {
            KinopoiskApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        _isInPipMode.value = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else if (isImmersiveFullscreen) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            hideSystemBarsNow()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && isImmersiveFullscreen && !_isInPipMode.value) {
            hideSystemBarsNow()
        }
    }

    fun setImmersiveFullscreen(enabled: Boolean) {
        isImmersiveFullscreen = enabled
        updatePipParams(autoEnter = enabled)
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            hideSystemBarsNow()
            // Re-apply after WebView / SurfaceView settles focus
            window.decorView.postDelayed({
                if (isImmersiveFullscreen && !_isInPipMode.value) hideSystemBarsNow()
            }, 180L)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            showSystemBarsNow()
        }
    }

    fun enterPlayerPictureInPicture() {
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .setAutoEnterEnabled(isImmersiveFullscreen)
                .build()
            enterPictureInPictureMode(params)
        }
    }

    /**
     * Toggles FLAG_SECURE when Incognito Mode is active so Android Recents hides posters
     * and playback frames (#87 / #88).
     */
    fun setScreenPrivacyFlag(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /**
     * Publishes dynamic "Продолжить: <Title>" App Shortcuts on the launcher icon (#4).
     */
    fun updateContinueWatchingShortcuts(items: List<Pair<String, String>>) {
        runCatching {
            val mgr = getSystemService(ShortcutManager::class.java) ?: return
            val shortcuts = items.take(3).map { (kpId, title) ->
                val shortLabel = if (title.length > 22) title.take(21) + "…" else title
                val deepIntent = Intent(Intent.ACTION_VIEW, Uri.parse("mauve://watch/$kpId"), this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                ShortcutInfo.Builder(this, "continue_$kpId")
                    .setShortLabel(shortLabel)
                    .setLongLabel("Продолжить: $title")
                    .setIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
                    .setIntent(deepIntent)
                    .build()
            }
            mgr.dynamicShortcuts = shortcuts
        }
    }

    fun reapplyFullscreenIfNeeded() {
        if (isImmersiveFullscreen && !_isInPipMode.value) {
            hideSystemBarsNow()
        }
    }

    private fun updatePipParams(autoEnter: Boolean) {
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .setAutoEnterEnabled(autoEnter)
                .build()
            setPictureInPictureParams(params)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                if (!uri.scheme.equals("mauve", ignoreCase = true)) return
                val host = uri.host?.lowercase().orEmpty()
                val seg = uri.lastPathSegment?.trim().orEmpty()
                when {
                    host == "watch" && seg.all(Char::isDigit) && seg.isNotEmpty() -> {
                        IncomingMediaIntentBus.emit(IncomingMediaAction.WatchKpId(seg))
                    }
                    (host == "title" || host == "movie" || host == "film") && seg.all(Char::isDigit) && seg.isNotEmpty() -> {
                        IncomingMediaIntentBus.emit(IncomingMediaAction.OpenDetailKpId(seg))
                    }
                    host == "search" -> {
                        val q = uri.getQueryParameter("q")?.trim().orEmpty()
                        if (q.isNotEmpty()) IncomingMediaIntentBus.emit(IncomingMediaAction.SearchQuery(q))
                    }
                }
            }
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("text/") == true) {
                    val raw = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                    if (raw.isEmpty()) return
                    val kpMatch = KP_LINK_REGEX.find(raw)
                    if (kpMatch != null) {
                        IncomingMediaIntentBus.emit(IncomingMediaAction.OpenDetailKpId(kpMatch.groupValues[2]))
                    } else {
                        val cleaned = raw.lines().firstOrNull { it.isNotBlank() }?.take(80).orEmpty()
                        if (cleaned.length >= 2) {
                            IncomingMediaIntentBus.emit(IncomingMediaAction.SearchQuery(cleaned))
                        }
                    }
                }
            }
        }
    }

    private fun hideSystemBarsNow() {
        val decor = window.decorView
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, decor).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun showSystemBarsNow() {
        val decor = window.decorView
        WindowCompat.getInsetsController(window, decor)
            .show(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        private val KP_LINK_REGEX = Regex("kinopoisk\\.ru/(film|series)/(\\d+)", RegexOption.IGNORE_CASE)
    }
}

tailrec fun Context.findMainActivity(): MainActivity? = when (this) {
    is MainActivity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}
