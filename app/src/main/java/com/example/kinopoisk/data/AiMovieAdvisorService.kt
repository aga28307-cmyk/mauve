package com.example.kinopoisk.data

import com.example.kinopoisk.domain.MediaType
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class AiMovieAdvisorService(
    private val catalogRepository: CatalogRepository = CatalogRepository(),
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    suspend fun recommendByInterests(
        prompt: String,
        model: AiModelOption,
        geminiApiKey: String,
        watchedMovies: List<CatalogMovie>,
        likedMovies: List<CatalogMovie>
    ): AiAdvisorResult = recommendConversational(
        prompt = prompt,
        mode = AiAdvisorMode.CHAT,
        history = emptyList(),
        excludedIds = emptySet(),
        model = model,
        geminiApiKey = geminiApiKey,
        watchedMovies = watchedMovies,
        likedMovies = likedMovies
    )

    /**
     * Multi-turn conversational KinoAI (#18 / #35):
     * supports follow-up refinements ("покороче", "без ужасов", "ещё варианты"),
     * "Кино на двоих" (two tastes intersection), and "По забытому сюжету" (scene/plot recall).
     */
    suspend fun recommendConversational(
        prompt: String,
        mode: AiAdvisorMode = AiAdvisorMode.CHAT,
        history: List<AiChatTurn> = emptyList(),
        excludedIds: Set<String> = emptySet(),
        model: AiModelOption = AiModelOption.BUILT_IN_SEMANTIC,
        geminiApiKey: String = "",
        watchedMovies: List<CatalogMovie> = emptyList(),
        likedMovies: List<CatalogMovie> = emptyList()
    ): AiAdvisorResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext AiAdvisorResult(
                summary = "Опишите ваше настроение, любимые жанры или сюжет — и ИИ подберёт фильмы.",
                recommendations = emptyList(),
                usedModelLabel = model.title
            )
        }

        val effectivePrompt = buildEffectivePrompt(cleanPrompt, mode, history)

        if (model == AiModelOption.GEMINI_FLASH && geminiApiKey.isNotBlank()) {
            val cloudResult = runCatching {
                requestGeminiRecommendations(
                    prompt = cleanPrompt,
                    mode = mode,
                    history = history,
                    excludedIds = excludedIds,
                    apiKey = geminiApiKey.trim(),
                    watchedMovies = watchedMovies,
                    likedMovies = likedMovies
                )
            }.getOrNull()

            if (cloudResult != null && cloudResult.recommendations.isNotEmpty()) {
                return@withContext cloudResult
            }
        }

        val fallbackNote = if (model == AiModelOption.GEMINI_FLASH && geminiApiKey.isBlank()) {
            " (укажите API-ключ Gemini для облачной модели)"
        } else {
            ""
        }

        when (mode) {
            AiAdvisorMode.MOVIE_FOR_TWO -> recommendMovieForTwo(
                prompt = effectivePrompt,
                excludedIds = excludedIds,
                watchedMovies = watchedMovies,
                likedMovies = likedMovies,
                labelSuffix = fallbackNote
            )
            AiAdvisorMode.FORGOTTEN_PLOT -> recommendByForgottenPlot(
                prompt = cleanPrompt,
                excludedIds = excludedIds,
                watchedMovies = watchedMovies,
                labelSuffix = fallbackNote
            )
            AiAdvisorMode.CHAT -> recommendWithSemanticEngine(
                prompt = effectivePrompt,
                watchedMovies = watchedMovies,
                likedMovies = likedMovies,
                excludedIds = excludedIds,
                labelSuffix = fallbackNote
            )
        }
    }

    private fun buildEffectivePrompt(
        prompt: String,
        mode: AiAdvisorMode,
        history: List<AiChatTurn>
    ): String {
        if (mode != AiAdvisorMode.CHAT || history.isEmpty()) return prompt
        val previousUserPrompts = history.filter { it.isUser }.takeLast(3).map { it.text.trim() }
        return if (previousUserPrompts.isEmpty()) {
            prompt
        } else {
            (previousUserPrompts + prompt).joinToString(" | ")
        }
    }

    internal suspend fun recommendMovieForTwo(
        prompt: String,
        excludedIds: Set<String> = emptySet(),
        watchedMovies: List<CatalogMovie> = emptyList(),
        likedMovies: List<CatalogMovie> = emptyList(),
        labelSuffix: String = ""
    ): AiAdvisorResult {
        val parts = prompt.split(Regex("\\s*(?:\\+|/|\\bпротив\\b|\\bvs\\b|\\bи\\b)\\s*", RegexOption.IGNORE_CASE))
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val tasteA = parts.getOrNull(0) ?: prompt
        val tasteB = parts.getOrNull(1) ?: ""

        if (tasteB.isBlank()) {
            return recommendWithSemanticEngine(
                prompt = prompt,
                watchedMovies = watchedMovies,
                likedMovies = likedMovies,
                excludedIds = excludedIds,
                labelSuffix = labelSuffix
            )
        }

        val lowerA = tasteA.lowercase()
        val lowerB = tasteB.lowercase()
        val conceptsA = SEMANTIC_CONCEPTS.filter { c -> c.triggers.any { lowerA.contains(it) } }
        val conceptsB = SEMANTIC_CONCEPTS.filter { c -> c.triggers.any { lowerB.contains(it) } }
        val genresA = conceptsA.flatMap { it.genres }.toSet()
        val genresB = conceptsB.flatMap { it.genres }.toSet()
        val wordsA = lowerA.split(Regex("[^a-zа-яё0-9]+")).filter { it.length >= 3 && it !in STOP_WORDS }
        val wordsB = lowerB.split(Regex("[^a-zа-яё0-9]+")).filter { it.length >= 3 && it !in STOP_WORDS }
        val watchedIds = watchedMovies.mapTo(HashSet()) { it.kpId }

        val scored = catalogRepository.getAllCuratedMovies()
            .filterNot { it.kpId in excludedIds }
            .map { movie ->
                val searchable = "${movie.title} ${movie.originalTitle} ${movie.synopsis} ${movie.genres.joinToString(" ")}".lowercase()
                var scoreA = 0.0
                var scoreB = 0.0
                if (movie.kpId in conceptsA.flatMap { it.boostIds }) scoreA += 28.0
                if (movie.kpId in conceptsB.flatMap { it.boostIds }) scoreB += 28.0
                scoreA += movie.genres.count { g -> genresA.any { it.equals(g, true) } } * 18.0
                scoreB += movie.genres.count { g -> genresB.any { it.equals(g, true) } } * 18.0
                scoreA += wordsA.count { searchable.contains(it) } * 12.0
                scoreB += wordsB.count { searchable.contains(it) } * 12.0

                // Strong intersection bonus when BOTH viewers get what they want
                val bothMatched = scoreA > 0.0 && scoreB > 0.0
                val intersectionBonus = if (bothMatched) 34.0 + minOf(scoreA, scoreB) * 0.6 else 0.0
                var total = scoreA + scoreB + intersectionBonus + (movie.ratingKp - 7.0).coerceAtLeast(0.0) * 4.0
                if (movie.kpId in watchedIds) total -= 20.0

                val matchPct = (70 + total * 0.25).roundToInt().coerceIn(74, 98)
                val reason = if (bothMatched) {
                    "Компромисс для двоих: «${tasteA.take(18)}» + «${tasteB.take(18)}»"
                } else if (scoreA >= scoreB) {
                    "Ближе к «${tasteA.take(22)}» • ${movie.genres.take(2).joinToString(" · ")}"
                } else {
                    "Ближе к «${tasteB.take(22)}» • ${movie.genres.take(2).joinToString(" · ")}"
                }
                Triple(movie, total, RecommendedMovie(movie, matchPct, reason))
            }
            .sortedByDescending { it.second }
            .take(6)
            .map { it.third }

        return AiAdvisorResult(
            summary = "Кино на двоих: подобрал фильмы на стыке «$tasteA» и «$tasteB», чтобы понравилось обоим.",
            recommendations = scored,
            usedModelLabel = "${AiModelOption.BUILT_IN_SEMANTIC.title} · На двоих$labelSuffix"
        )
    }

    internal suspend fun recommendByForgottenPlot(
        prompt: String,
        excludedIds: Set<String> = emptySet(),
        watchedMovies: List<CatalogMovie> = emptyList(),
        labelSuffix: String = ""
    ): AiAdvisorResult {
        val lower = prompt.lowercase()
        val watchedBoostIds = watchedMovies.mapTo(HashSet()) { it.kpId }
        val keywords = lower.split(Regex("[^a-zа-яё0-9]+"))
            .filter { it.length >= 4 && it !in STOP_WORDS && it !in PLOT_NOISE_WORDS }
            .distinct()

        val scoredLocal = catalogRepository.getAllCuratedMovies()
            .filterNot { it.kpId in excludedIds }
            .map { movie ->
                val searchable = "${movie.title} ${movie.originalTitle} ${movie.synopsis} ${movie.genres.joinToString(" ")} ${movie.cast.joinToString(" ") { it.name }}".lowercase()
                var hits = 0
                val matchedTokens = mutableListOf<String>()
                for (kw in keywords) {
                    val stem = kw.take(minOf(kw.length, 5))
                    if (searchable.contains(kw) || (stem.length >= 4 && searchable.contains(stem))) {
                        hits++
                        if (matchedTokens.size < 3) matchedTokens.add(kw)
                    }
                }
                val watchedBonus = if (movie.kpId in watchedBoostIds) 4.0 else 0.0
                val score = hits * 20.0 + watchedBonus + (movie.ratingKp - 7.0).coerceAtLeast(0.0) * 2.0
                val pct = (65 + hits * 11).coerceIn(70, 97)
                val reason = if (matchedTokens.isNotEmpty()) {
                    "Совпадение по сюжету: ${matchedTokens.joinToString(", ")}"
                } else {
                    "Похожая атмосфера и сюжет"
                }
                Triple(movie, score, RecommendedMovie(movie, pct, reason))
            }
            .filter { it.second > 12.0 }
            .sortedByDescending { it.second }
            .take(4)
            .map { it.third }
            .toMutableList()

        val seenIds = (scoredLocal.map { it.movie.kpId } + excludedIds).toMutableSet()
        val searchQueries = buildList {
            Regex("[«\"]([^»\"]{2,40})[»\"]").findAll(prompt).forEach { add(it.groupValues[1].trim()) }
            if (keywords.size >= 2) add(keywords.take(2).joinToString(" "))
            if (keywords.isNotEmpty()) add(keywords.first())
        }.distinct().take(2)

        for (q in searchQueries) {
            val onlineHits = catalogRepository.searchOnline(q)
            for (hit in onlineHits) {
                if (seenIds.add(hit.kpId)) {
                    scoredLocal.add(
                        RecommendedMovie(
                            movie = hit,
                            matchPercent = if (hit.ratingKp >= 7.8) 88 else 81,
                            reason = "Найдено по описанию «$q»"
                        )
                    )
                    if (scoredLocal.size >= 6) break
                }
            }
            if (scoredLocal.size >= 6) break
        }

        val summary = if (scoredLocal.isNotEmpty()) {
            "Похоже, вы ищете один из этих фильмов. Если не угадал — добавьте деталь про актёра, год или концовку."
        } else {
            "Не нашёл точного совпадения в локальной базе — уточните жанр, актёра или подключите Gemini 2.5 Flash для глубокого поиска по сюжету."
        }

        return AiAdvisorResult(
            summary = summary,
            recommendations = scoredLocal.take(6),
            usedModelLabel = "${AiModelOption.BUILT_IN_SEMANTIC.title} · По сюжету$labelSuffix"
        )
    }

    internal suspend fun recommendWithSemanticEngine(
        prompt: String,
        watchedMovies: List<CatalogMovie>,
        likedMovies: List<CatalogMovie>,
        excludedIds: Set<String> = emptySet(),
        labelSuffix: String = ""
    ): AiAdvisorResult {
        val lower = prompt.lowercase()
        val watchedIds = watchedMovies.map { it.kpId }.toSet()
        val likedGenres = likedMovies.flatMap { it.genres }.map { it.lowercase() }.toSet()

        val wantsSeries = SERIES_HINTS.any { lower.contains(it) }
        val wantsFilm = FILM_HINTS.any { lower.contains(it) }
        val wantsFresh = FRESH_HINTS.any { lower.contains(it) }
        val wantsClassic = CLASSIC_HINTS.any { lower.contains(it) }
        val wantsShorter = SHORTER_HINTS.any { lower.contains(it) }
        val avoidHorror = NO_HORROR_HINTS.any { lower.contains(it) }

        val matchedConcepts = SEMANTIC_CONCEPTS.filter { concept ->
            concept.triggers.any { trigger -> lower.contains(trigger) }
        }

        val targetGenres = matchedConcepts.flatMap { it.genres }.toSet()
        val preferredIds = matchedConcepts.flatMap { it.boostIds }.toSet()
        val conceptLabels = matchedConcepts.map { it.label }.distinct().take(3)

        // Score internal catalog semantically
        val scoredCurated = catalogRepository.getAllCuratedMovies()
            .filterNot { it.kpId in excludedIds }
            .filterNot { movie ->
                avoidHorror && movie.genres.any { it.contains("ужас", ignoreCase = true) || it.contains("хоррор", ignoreCase = true) }
            }
            .map { movie ->
                var score = 0.0
                val reasons = mutableListOf<String>()

                if (movie.kpId in preferredIds) {
                    score += 36.0
                }

                val matchedGenres = movie.genres.filter { g ->
                    targetGenres.any { tg -> g.equals(tg, ignoreCase = true) }
                }
                if (matchedGenres.isNotEmpty()) {
                    score += matchedGenres.size * 18.0
                    reasons.add(matchedGenres.take(2).joinToString(", "))
                }

                // Direct lexical overlap with title, original title, or synopsis
                val searchable = "${movie.title} ${movie.originalTitle} ${movie.synopsis} ${movie.genres.joinToString(" ")}".lowercase()
                val promptWords = lower.split(Regex("[^a-zа-яё0-9]+"))
                    .filter { it.length >= 4 && it !in STOP_WORDS }
                val lexicalHits = promptWords.count { searchable.contains(it) }
                if (lexicalHits > 0) {
                    score += lexicalHits * 12.0
                }

                if (wantsSeries && movie.mediaType == MediaType.SERIES) {
                    score += 22.0
                    reasons.add("сериал")
                } else if (wantsFilm && movie.mediaType == MediaType.FILM) {
                    score += 14.0
                }

                if (wantsShorter) {
                    val mins = parseDurationMinutes(movie.duration)
                    if (mins in 1..125) {
                        score += 20.0
                        reasons.add("до 2 часов")
                    } else if (mins > 145) {
                        score -= 18.0
                    }
                }

                if (wantsFresh && movie.year >= 2020) {
                    score += 18.0
                    reasons.add("свежий релиз ${movie.year}")
                } else if (wantsClassic && movie.year in 1990..2012) {
                    score += 16.0
                    reasons.add("классика ${movie.year}")
                }

                // Subtle boost for user's liked genres, penalty for already watched
                if (movie.genres.any { it.lowercase() in likedGenres }) {
                    score += 6.0
                }
                if (movie.kpId in watchedIds) {
                    score -= 22.0
                }

                score += (movie.ratingKp - 7.0).coerceAtLeast(0.0) * 4.5

                val matchPct = (68 + score * 0.34).roundToInt().coerceIn(72, 98)
                val reasonText = buildString {
                    if (conceptLabels.isNotEmpty()) {
                        append(conceptLabels.first())
                    } else if (reasons.isNotEmpty()) {
                        append("Подходит под запрос")
                    } else {
                        append("Сильный выбор по рейтингу")
                    }
                    if (reasons.isNotEmpty()) {
                        append(" • ")
                        append(reasons.distinct().take(2).joinToString(" · "))
                    }
                }

                Triple(movie, score, RecommendedMovie(movie, matchPct, reasonText))
            }.sortedByDescending { it.second }

        val topCurated = scoredCurated.take(5).map { it.third }.toMutableList()
        val seenIds = (topCurated.map { it.movie.kpId } + excludedIds).toMutableSet()

        // Also run a targeted online Kinopoisk suggest search for extra real discoveries
        val onlineQueries = buildOnlineSearchQueries(prompt, matchedConcepts)
        for (q in onlineQueries.take(2)) {
            val onlineHits = catalogRepository.searchOnline(q)
            for (hit in onlineHits) {
                if (hit.kpId !in watchedIds && seenIds.add(hit.kpId)) {
                    val reason = if (conceptLabels.isNotEmpty()) {
                        "Найдено по теме «${conceptLabels.first()}»"
                    } else {
                        "Найдено по вашему описанию «$q»"
                    }
                    topCurated.add(
                        RecommendedMovie(
                            movie = hit,
                            matchPercent = if (hit.ratingKp >= 8.0) 91 else 84,
                            reason = reason
                        )
                    )
                    if (topCurated.size >= 7) break
                }
            }
            if (topCurated.size >= 7) break
        }

        val summary = buildString {
            if (conceptLabels.isNotEmpty()) {
                append("Подобрал фильмы по вашему настроению: ${conceptLabels.joinToString(", ").lowercase()}.")
            } else {
                append("Проанализировал ваш запрос и выбрал наиболее подходящие фильмы и сериалы.")
            }
            if (watchedIds.isNotEmpty()) {
                append(" Уже просмотренное сдвинуто вниз.")
            }
        }

        return AiAdvisorResult(
            summary = summary,
            recommendations = topCurated.take(6),
            usedModelLabel = "${AiModelOption.BUILT_IN_SEMANTIC.title}$labelSuffix"
        )
    }

    private suspend fun requestGeminiRecommendations(
        prompt: String,
        mode: AiAdvisorMode = AiAdvisorMode.CHAT,
        history: List<AiChatTurn> = emptyList(),
        excludedIds: Set<String> = emptySet(),
        apiKey: String,
        watchedMovies: List<CatalogMovie>,
        likedMovies: List<CatalogMovie>
    ): AiAdvisorResult? {
        val likedText = likedMovies.take(6).joinToString(", ") { it.title }.ifBlank { "пока нет" }
        val watchedText = watchedMovies.take(10).joinToString(", ") { it.title }.ifBlank { "пока нет" }
        val historyContext = history.takeLast(6).joinToString("\n") { turn ->
            val role = if (turn.isUser) "Пользователь" else "Ассистент"
            val titles = turn.result?.recommendations?.joinToString(", ") { it.movie.title }.orEmpty()
            if (titles.isNotBlank()) "$role: ${turn.text} [Предложено: $titles]" else "$role: ${turn.text}"
        }
        val modeGuidance = when (mode) {
            AiAdvisorMode.CHAT -> "Веди живой диалог: учитывай уточнения из предыдущих сообщений («покороче», «без ужасов», «другие варианты») и не повторяй уже предложенные фильмы."
            AiAdvisorMode.MOVIE_FOR_TWO -> "Режим «Кино на двоих»: пользователь указал два разных вкуса. Найди 5 фильмов, которые станут идеальным компромиссом для ОБОИХ зрителей."
            AiAdvisorMode.FORGOTTEN_PLOT -> "Режим «По забытому сюжету»: пользователь пытается вспомнить название фильма по сцене, персонажу или финалу. Угадай наиболее вероятные реальные фильмы/сериалы."
        }

        val systemInstruction = """
            Ты — ИИ-киносоветник в российском приложении-кинотеатре.
            $modeGuidance
            Подбери 5 реальных фильмов или сериалов.
            Избегай фильмов из списка уже просмотренных (если это не режим поиска забытого сюжета).
            Учитывай понравившиеся фильмы пользователя: $likedText.
            Уже просмотренные: $watchedText.
            Ответь СТРОГО валидным JSON без лишнего текста:
            {
              "summary": "Короткий живой комментарий на русском (1-2 предложения)",
              "movies": [
                {"title": "Русское название фильма", "year": 2014, "matchPercent": 95, "reason": "Почему подходит (до 8 слов)"}
              ]
            }
        """.trimIndent()

        val userBlock = buildString {
            append(systemInstruction)
            if (historyContext.isNotBlank()) {
                append("\n\nПредыдущий диалог:\n")
                append(historyContext)
            }
            append("\n\nНовый запрос пользователя: ")
            append(prompt)
        }

        val payloadMap = mapOf(
            "contents" to listOf(
                mapOf(
                    "role" to "user",
                    "parts" to listOf(
                        mapOf("text" to userBlock)
                    )
                )
            ),
            "generationConfig" to mapOf(
                "temperature" to if (mode == AiAdvisorMode.FORGOTTEN_PLOT) 0.35 else 0.7,
                "responseMimeType" to "application/json"
            )
        )

        val jsonBody = mapAdapter.toJson(payloadMap)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey.trim())
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val responseText = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body.string()
        }

        val parsedDraft = parseGeminiJsonResponse(responseText) ?: return null
        val watchedIds = watchedMovies.map { it.kpId }.toSet()
        val resolvedRecommendations = mutableListOf<RecommendedMovie>()
        val seenIds = mutableSetOf<String>()

        for (item in parsedDraft.items) {
            val matchedMovie = findLocalByTitle(item.title, item.year)
                ?: catalogRepository.searchOnline(item.title).let { online ->
                    if (item.year > 1900) {
                        online.firstOrNull { kotlin.math.abs(it.year - item.year) <= 1 } ?: online.firstOrNull()
                    } else {
                        online.firstOrNull()
                    }
                }
                ?: continue
            if (mode != AiAdvisorMode.FORGOTTEN_PLOT && matchedMovie.kpId in watchedIds) continue
            if (matchedMovie.kpId in excludedIds) continue
            if (seenIds.add(matchedMovie.kpId)) {
                resolvedRecommendations.add(
                    RecommendedMovie(
                        movie = matchedMovie,
                        matchPercent = item.matchPercent.coerceIn(75, 99),
                        reason = item.reason.ifBlank { "Подобрано Gemini по вашему запросу" }
                    )
                )
            }
        }

        if (resolvedRecommendations.isEmpty()) return null

        return AiAdvisorResult(
            summary = parsedDraft.summary.ifBlank { "Gemini подобрал фильмы по вашему описанию:" },
            recommendations = resolvedRecommendations,
            usedModelLabel = AiModelOption.GEMINI_FLASH.title
        )
    }

    internal data class ParsedLlmItem(
        val title: String,
        val year: Int = 0,
        val matchPercent: Int,
        val reason: String
    )

    internal data class ParsedLlmDraft(
        val summary: String,
        val items: List<ParsedLlmItem>
    )

    internal fun parseGeminiJsonResponse(rawApiResponse: String): ParsedLlmDraft? {
        val root = runCatching { mapAdapter.fromJson(rawApiResponse) }.getOrNull() ?: return null
        val candidates = root["candidates"] as? List<*> ?: return null
        val firstCandidate = candidates.firstOrNull() as? Map<*, *> ?: return null
        val content = firstCandidate["content"] as? Map<*, *> ?: return null
        val parts = content["parts"] as? List<*> ?: return null
        // Gemini 2.5 models may include thinking parts (`thought == true`); scan non-thought text parts
        val candidateTexts = parts.mapNotNull { part ->
            val pMap = part as? Map<*, *> ?: return@mapNotNull null
            if (pMap["thought"] == true) return@mapNotNull null
            (pMap["text"] as? String)?.takeIf { it.isNotBlank() }
        }
        for (text in candidateTexts) {
            parseAdvisorJsonPayload(text)?.let { return it }
        }
        return null
    }

    internal fun parseAdvisorJsonPayload(rawJsonOrMarkdown: String): ParsedLlmDraft? {
        val cleaned = rawJsonOrMarkdown
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        if (jsonStart == -1 || jsonEnd <= jsonStart) return null

        val slice = cleaned.substring(jsonStart, jsonEnd + 1)
        val obj = runCatching { mapAdapter.fromJson(slice) }.getOrNull() ?: return null
        val summary = (obj["summary"] as? String).orEmpty().trim()
        val rawMovies = obj["movies"] as? List<*> ?: return null

        val items = rawMovies.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val title = (map["title"] as? String)?.trim().orEmpty()
            if (title.isBlank()) return@mapNotNull null
            val year = (map["year"] as? Number)?.toInt() ?: 0
            val pct = (map["matchPercent"] as? Number)?.toInt() ?: 92
            val reason = (map["reason"] as? String)?.trim().orEmpty()
            ParsedLlmItem(title = title, year = year, matchPercent = pct, reason = reason)
        }
        return ParsedLlmDraft(summary = summary, items = items)
    }

    private fun findLocalByTitle(title: String, expectedYear: Int = 0): CatalogMovie? {
        val lower = title.trim().lowercase()
        val all = catalogRepository.getAllCuratedMovies()
        val exactMatches = all.filter {
            it.title.equals(lower, ignoreCase = true) ||
                it.originalTitle.equals(lower, ignoreCase = true)
        }
        if (exactMatches.isNotEmpty()) {
            return if (expectedYear > 1900) {
                exactMatches.firstOrNull { it.year == 0 || kotlin.math.abs(it.year - expectedYear) <= 1 }
            } else {
                exactMatches.first()
            }
        }
        // Only allow substring match for sufficiently long titles with close length & matching year
        if (lower.length < 5) return null
        return all.firstOrNull { movie ->
            val t = movie.title.lowercase()
            val lenClose = kotlin.math.abs(t.length - lower.length) <= 6
            val yearOk = expectedYear <= 1900 || movie.year <= 1900 || kotlin.math.abs(movie.year - expectedYear) <= 1
            lenClose && yearOk && (t.contains(lower) || lower.contains(t))
        }
    }

    private fun buildOnlineSearchQueries(
        prompt: String,
        matchedConcepts: List<SemanticConcept>
    ): List<String> {
        val queries = mutableListOf<String>()
        // Extract quoted titles if the user wrote e.g. "как «Семь»"
        Regex("[«\"]([^»\"]{2,40})[»\"]").findAll(prompt).forEach { match ->
            queries.add(match.groupValues[1].trim())
        }
        matchedConcepts.forEach { concept ->
            concept.onlineSeedQueries.forEach { queries.add(it) }
        }
        if (queries.isEmpty()) {
            val words = prompt.trim().split(Regex("\\s+")).filter { it.length >= 4 }.take(2)
            if (words.isNotEmpty()) queries.add(words.joinToString(" "))
        }
        return queries.distinct()
    }

    private data class SemanticConcept(
        val label: String,
        val triggers: List<String>,
        val genres: List<String>,
        val boostIds: List<String>,
        val onlineSeedQueries: List<String> = emptyList()
    )

    private fun parseDurationMinutes(duration: String): Int {
        if (duration.isBlank()) return 0
        val hours = Regex("(\\d+)\\s*ч").find(duration)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val mins = Regex("(\\d+)\\s*мин").find(duration)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        return hours * 60 + mins
    }

    companion object {
        private val SERIES_HINTS = listOf("сериал", "сезон", "серий", "шоу", "на выходные", "долгий")
        private val FILM_HINTS = listOf("фильм", "полнометраж", "на один вечер", "кино на вечер")
        private val FRESH_HINTS = listOf("нов", "свеж", "современн", "2023", "2024", "2025", "последн")
        private val CLASSIC_HINTS = listOf("классик", "культов", "старый", "90-х", "легендарн")
        private val SHORTER_HINTS = listOf("покороч", "коротк", "до 2 час", "не длинн", "быстр", "до 120")
        private val NO_HORROR_HINTS = listOf("без ужас", "не страшн", "без хоррор", "без скример")

        private val STOP_WORDS = setOf(
            "хочу", "посмотреть", "посоветуй", "подбери", "что-нибудь", "фильм", "фильмы",
            "кино", "сериал", "сериалы", "очень", "просто", "вечер", "такой", "чтобы", "меня"
        )

        private val PLOT_NOISE_WORDS = setOf(
            "помню", "название", "забыл", "забыла", "сюжет", "сцена", "момент", "главный",
            "герой", "конце", "потом", "когда", "который", "которая", "какой", "вроде", "там"
        )

        private val SEMANTIC_CONCEPTS = listOf(
            SemanticConcept(
                label = "Космос и фантастика",
                triggers = listOf("космос", "планет", "галакт", "фантаст", "будущ", "врем", "sci-fi", "нолан", "вильнёв", "вильнев"),
                genres = listOf("Фантастика", "Приключения"),
                boostIds = listOf("258687", "4540126", "409424", "447301", "301"),
                onlineSeedQueries = listOf("Марсианин", "Прибытие", "Бегущий по лезвию 2049")
            ),
            SemanticConcept(
                label = "Запутанный триллер и головоломка",
                triggers = listOf("триллер", "твист", "запутан", "концовк", "головолом", "психолог", "детектив", "расследован", "мрачн", "финчер", "сон", "разум"),
                genres = listOf("Триллер", "Детектив", "Криминал"),
                boostIds = listOf("447301", "361", "502838", "111543"),
                onlineSeedQueries = listOf("Остров проклятых", "Семь", "Престиж")
            ),
            SemanticConcept(
                label = "Сильная драма и эмоции",
                triggers = listOf("драм", "грустн", "до слёз", "до слез", "трогательн", "смысл", "философ", "жизненн", "вдохнов", "биограф", "истор"),
                genres = listOf("Драма", "Биография", "История"),
                boostIds = listOf("435", "326", "535341", "4664634", "1115471"),
                onlineSeedQueries = listOf("Форрест Гамп", "Список Шиндлера", "Одержимость")
            ),
            SemanticConcept(
                label = "Лёгкая комедия и хорошее настроение",
                triggers = listOf("комед", "смешн", "весел", "весё", "лёгк", "легк", "уютн", "отдохн", "расслаб", "юмор", "посмеят"),
                genres = listOf("Комедия", "Мелодрама"),
                boostIds = listOf("535341", "77044", "1143242", "462682"),
                onlineSeedQueries = listOf("Отель Гранд Будапешт", "Мальчишник в Вегасе", "Невероятная жизнь Уолтера Митти")
            ),
            SemanticConcept(
                label = "Криминал, аферы и драйв",
                triggers = listOf("криминал", "маф", "гангстер", "банд", "ограб", "афер", "деньг", "улиц", "ричи", "тарантино"),
                genres = listOf("Криминал", "Боевик", "Триллер"),
                boostIds = listOf("404900", "1143242", "462682", "5304403", "111543"),
                onlineSeedQueries = listOf("Криминальное чтиво", "Большой куш", "Отступники")
            ),
            SemanticConcept(
                label = "Аниме и анимация",
                triggers = listOf("аниме", "япон", "мульт", "анимац", "миядзак", "манг", "титан", "аркейн"),
                genres = listOf("Аниме", "Фэнтези"),
                boostIds = listOf("4445150", "370", "749374"),
                onlineSeedQueries = listOf("Твоё имя", "Ходячий замок", "Тетрадь смерти")
            ),
            SemanticConcept(
                label = "Эпичное фэнтези и приключения",
                triggers = listOf("фэнтез", "маг", "дракон", "средневек", "приключ", "эпич", "кольц", "трон", "мисти"),
                genres = listOf("Фэнтези", "Приключения"),
                boostIds = listOf("464963", "328", "1115471", "915196"),
                onlineSeedQueries = listOf("Ведьмак", "Хоббит", "Пираты Карибского моря")
            ),
            SemanticConcept(
                label = "Киберпанк, хакеры и технологии",
                triggers = listOf("кибер", "хакер", "программ", "виртуал", "ии", "робот", "матриц", "технолог"),
                genres = listOf("Фантастика", "Боевик"),
                boostIds = listOf("301", "447301", "4445150"),
                onlineSeedQueries = listOf("Мистер Робот", "Из машины", "Первому игроку приготовиться")
            )
        )

        private fun defaultClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build()
        }
    }
}
