package com.example.kinopoisk.data

import androidx.compose.runtime.Immutable
import com.example.kinopoisk.domain.MediaType
import kotlinx.serialization.Serializable

enum class CatalogFilter(val label: String) {
    ALL("Все"),
    TOP_250("Топ 250"),
    FILMS("Фильмы"),
    SERIES("Сериалы"),
    NEW("Новинки"),
    SCIFI("Фантастика"),
    DRAMA("Драма"),
    THRILLER("Триллер"),
    ANIME("Аниме"),
    COMEDY("Комедия")
}

enum class WishlistFilter(val label: String) {
    ALL("Все"),
    PENDING("Осталось"),
    COMPLETED("Просмотрено")
}

enum class RecommendationBasis(
    val title: String,
    val shortLabel: String,
    val description: String
) {
    WATCHED(
        title = "По истории просмотров",
        shortLabel = "По просмотрам",
        description = "На основе фильмов и сериалов, которые вы уже посмотрели."
    ),
    LIKED(
        title = "По лайкам и избранному",
        shortLabel = "По лайкам",
        description = "На основе фильмов с лайком и сохранённых в избранное."
    )
}

enum class AiModelOption(
    val title: String,
    val badge: String,
    val description: String
) {
    BUILT_IN_SEMANTIC(
        title = "KinoAI",
        badge = "Встроенная",
        description = "Встроенная, без ключа"
    ),
    GEMINI_FLASH(
        title = "Gemini 2.5 Flash",
        badge = "Google LLM",
        description = "Google LLM · по описанию"
    )
}

enum class AiAdvisorMode(
    val label: String,
    val subtitle: String,
    val placeholder: String
) {
    CHAT(
        label = "Диалог",
        subtitle = "Уточняйте: «покороче», «без ужасов», «ещё варианты»",
        placeholder = "Например: мрачный детектив в дождливом городе или фантастика в духе Интерстеллара"
    ),
    MOVIE_FOR_TWO(
        label = "На двоих",
        subtitle = "Подберём компромиссный фильм под два разных вкуса",
        placeholder = "Например: фантастика + романтическая комедия"
    ),
    FORGOTTEN_PLOT(
        label = "По сюжету",
        subtitle = "Опишите сцену, финал или деталь — найдём название",
        placeholder = "Например: астронавт попадает в библиотеку за шкафом дочери и шлёт код морзе"
    )
}

@Immutable
data class AiChatTurn(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val mode: AiAdvisorMode = AiAdvisorMode.CHAT,
    val result: AiAdvisorResult? = null
)

@Immutable
data class SeriesProgressState(
    val kpId: String,
    val seasonCount: Int = 1,
    val episodesPerSeason: Int = 10,
    val watchedEpisodes: Set<String> = emptySet(),
    val currentSeason: Int = 1
) {
    val totalEpisodes: Int
        get() = (seasonCount.coerceAtLeast(1) * episodesPerSeason.coerceAtLeast(1))

    val watchedCount: Int
        get() = watchedEpisodes.size

    val progressFraction: Float
        get() = if (totalEpisodes <= 0) 0f else (watchedCount.toFloat() / totalEpisodes.toFloat()).coerceIn(0f, 1f)

    val nextUnwatched: Pair<Int, Int>?
        get() {
            for (s in 1..seasonCount.coerceAtLeast(1)) {
                for (e in 1..episodesPerSeason.coerceAtLeast(1)) {
                    if (episodeCode(s, e) !in watchedEpisodes) return s to e
                }
            }
            return null
        }

    val nextUnwatchedLabel: String?
        get() = nextUnwatched?.let { (s, e) -> episodeCode(s, e) }

    fun watchedCountInSeason(season: Int): Int {
        val prefix = String.format(java.util.Locale.US, "S%02dE", season.coerceAtLeast(1))
        return watchedEpisodes.count { it.startsWith(prefix) }
    }

    companion object {
        fun episodeCode(season: Int, episode: Int): String {
            return String.format(
                java.util.Locale.US,
                "S%02dE%02d",
                season.coerceAtLeast(1),
                episode.coerceAtLeast(1)
            )
        }
    }
}

@Immutable
data class MovieTimecodeNote(
    val id: String,
    val kpId: String,
    val positionSeconds: Long,
    val text: String,
    val isSpoiler: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    val formattedTimecode: String
        get() = formatPlaybackTime(positionSeconds)
}

@Immutable
data class HandoffConfig(
    val host: String = "",
    val pin: String = ""
) {
    val isConfigured: Boolean
        get() = host.isNotBlank() && pin.isNotBlank()
}

@Immutable
data class HandoffPayload(
    val kpId: String,
    val title: String,
    val mediaType: MediaType = MediaType.FILM,
    val positionSeconds: Long = 0L,
    val season: Int = 0,
    val episode: Int = 0,
    val posterUrl: String = "",
    val fromDevice: String = "Mauve",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Immutable
data class MovieCollection(
    val id: String,
    val name: String,
    val emoji: String = "🎬",
    val kpIds: List<String> = emptyList(),
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Immutable
data class MirrorHealthSnapshot(
    val mirror: PlayerMirror,
    val ewmaLatencyMs: Long = 0L,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val lastFailureEpochMs: Long = 0L
) {
    val badgeText: String
        get() = when {
            failureCount > successCount && failureCount > 0 -> "Сбой"
            ewmaLatencyMs > 0L -> "${ewmaLatencyMs} мс"
            else -> mirror.label
        }
}

@Immutable
data class RecommendedMovie(
    val movie: CatalogMovie,
    val matchPercent: Int,
    val reason: String
)

@Immutable
data class AiAdvisorResult(
    val summary: String,
    val recommendations: List<RecommendedMovie>,
    val usedModelLabel: String
)

enum class SourceSelectionMode(val label: String, val shortLabel: String) {
    AUTO("Автоподбор рабочего источника", "Авто"),
    MANUAL("Ручной выбор источника", "Ручной")
}

enum class OfflineDownloadStatus {
    DOWNLOADING,
    COMPLETED,
    FAILED
}

@Immutable
data class OfflineDownloadItem(
    val id: String,
    val kpId: String,
    val title: String,
    val posterUrl: String,
    val quality: Int = 720,
    val audioName: String = "",
    val fileName: String,
    val filePath: String,
    val status: OfflineDownloadStatus = OfflineDownloadStatus.DOWNLOADING,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val errorMessage: String = ""
)

enum class PlayerMirror(val label: String, val host: String) {
    KINOKINO_RED("Сервер 1", "kinokino.red"),
    SSPOISK("Сервер 2", "www.sspoisk.ru")
}

enum class VideoQuality(val label: String, val shortLabel: String, val resolutionHint: Int?) {
    AUTO("Авто", "Авто", null),
    Q1080("1080p Full HD", "1080p", 1080),
    Q720("720p HD", "720p", 720),
    Q480("480p SD", "480p", 480),
    Q360("360p", "360p", 360)
}

enum class PlaybackSpeed(val rate: Float, val label: String) {
    X0_5(0.5f, "0.5×"),
    X0_75(0.75f, "0.75×"),
    X1_0(1.0f, "1.0×"),
    X1_25(1.25f, "1.25×"),
    X1_5(1.5f, "1.5×"),
    X1_75(1.75f, "1.75×"),
    X2_0(2.0f, "2.0×")
}

enum class AudioTrackPreset(val label: String, val shortLabel: String, val keywords: List<String>) {
    AUTO("Авто (по умолчанию)", "Авто", emptyList()),
    DUB("Дубляж", "Дубляж", listOf("дубл", "dub", "пифагор", "мост", "полное дубл", "рус")),
    MULTI("Многоголосый", "Многогол.", listOf("многогол", "mvo", "tvshows", "jaskier", "newstudio")),
    LOSTFILM("LostFilm", "LostFilm", listOf("lostfilm", "лостфильм")),
    HDREZKA("HDRezka Studio", "HDRezka", listOf("hdrezka", "резка", "rezka")),
    RHS("Red Head Sound", "RHS", listOf("red head", "rhs", "ред хед")),
    CUBIC("Кубик в кубе", "Кубик", listOf("кубик", "kubik")),
    ANILIBRIA("АниЛибрия / Аниме", "АниЛибрия", listOf("anilibria", "анилибрия", "anidub", "анимаунт", "субт")),
    ORIGINAL("Оригинал / Субтитры", "Оригинал", listOf("ориг", "orig", "sub", "субт", "eng"))
}

@Immutable
data class DetectedPlayerTrack(
    val index: Int,
    val label: String,
    val isActive: Boolean
) {
    val cleanLabel: String
        get() {
            val stripped = label
                .replace(Regex("^\\d+\\s*::\\s*"), "")
                .replace(Regex("^\\d+\\s*[-:]\\s*"), "")
                .trim()
            return if (
                stripped.isBlank() ||
                stripped.equals("не указано", ignoreCase = true) ||
                stripped == "-"
            ) {
                "Поток ${index + 1}"
            } else {
                stripped
            }
        }
}

@Immutable
data class PlayerSettingsState(
    val quality: VideoQuality = VideoQuality.AUTO,
    val speed: PlaybackSpeed = PlaybackSpeed.X1_0,
    val audioPreset: AudioTrackPreset = AudioTrackPreset.AUTO,
    val customVoiceover: String = "",
    val selectedTrackIndex: Int? = null,
    val detectedTracks: List<DetectedPlayerTrack> = emptyList(),
    val sourceSelectionMode: SourceSelectionMode = SourceSelectionMode.AUTO
) {
    val effectiveAudioKeywords: List<String>
        get() {
            val custom = customVoiceover.trim()
            return if (custom.isNotEmpty()) {
                listOf(custom.lowercase()) + audioPreset.keywords
            } else {
                audioPreset.keywords
            }
        }

    val defaultAudioSummaryLabel: String
        get() = customVoiceover.trim().takeIf { it.isNotEmpty() }?.take(14) ?: audioPreset.shortLabel

    val activeAudioLabel: String
        get() {
            val activeDetected = detectedTracks.firstOrNull { it.index == selectedTrackIndex }
                ?: detectedTracks.firstOrNull { it.isActive }
            return activeDetected?.cleanLabel?.take(16) ?: defaultAudioSummaryLabel
        }
}

@Immutable
data class WishlistItem(
    val id: String,
    val rawTitle: String,
    val isCompleted: Boolean = false,
    val isSearching: Boolean = false,
    val matchedMovie: CatalogMovie? = null
) {
    val displayTitle: String
        get() = matchedMovie?.title ?: rawTitle
}

@Immutable
data class WatchedItem(
    val movie: CatalogMovie,
    val watchedAtLabel: String = "Просмотрено"
)

@Immutable
data class PlaybackProgress(
    val kpId: String,
    val positionSeconds: Long,
    val durationSeconds: Long = 0L,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    val canResume: Boolean
        get() = positionSeconds >= 10L

    val progressFraction: Float
        get() {
            val denom = if (durationSeconds > 60L) durationSeconds else 6600L
            return (positionSeconds.toFloat() / denom.toFloat()).coerceIn(0.03f, 0.98f)
        }

    val formattedPosition: String
        get() = formatPlaybackTime(positionSeconds)

    val formattedDuration: String
        get() = if (durationSeconds > 0L) formatPlaybackTime(durationSeconds) else ""
}

fun formatPlaybackTime(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@Immutable
@Serializable
data class MovieCastMember(
    val name: String,
    val role: String = "",
    val photoUrl: String = ""
) {
    val initials: String
        get() = name
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "?" }
}

@Immutable
@Serializable
data class CatalogMovie(
    val kpId: String,
    val title: String,
    val originalTitle: String = "",
    val year: Int = 0,
    val ratingKp: Double = 0.0,
    val mediaType: MediaType = MediaType.FILM,
    val genres: List<String> = emptyList(),
    val country: String = "",
    val duration: String = "",
    val synopsis: String = "",
    val posterUrl: String = defaultPosterUrl(kpId),
    val backdropUrl: String = "",
    val qualityTag: String = "4K · HDR",
    val ageRating: String = "",
    val cast: List<MovieCastMember> = emptyList(),
    val accentHex: Long = 0xFF3E180B,
    val isFeatured: Boolean = false,
    val isTop250: Boolean = false,
    val isNewRelease: Boolean = false
) {
    val pathSegment: String
        get() = if (mediaType == MediaType.SERIES) "series" else "film"

    val effectiveBackdropUrl: String
        get() = backdropUrl.ifBlank { posterUrl }

    fun watchUrl(mirror: PlayerMirror = PlayerMirror.KINOKINO_RED): String {
        return "https://${mirror.host}/$pathSegment/$kpId/"
    }

    val formattedRating: String
        get() = if (ratingKp > 0.0) String.format(java.util.Locale.US, "%.1f", ratingKp) else ""

    val mediaTypeLabel: String
        get() = if (mediaType == MediaType.SERIES) "Сериал" else "Фильм"

    companion object {
        fun defaultPosterUrl(kpId: String): String {
            return "https://st.kp.yandex.net/images/film_big/$kpId.jpg"
        }
    }
}
