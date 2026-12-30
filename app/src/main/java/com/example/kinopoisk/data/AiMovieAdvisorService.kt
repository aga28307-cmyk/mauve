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
    ): AiAdvisorResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext AiAdvisorResult(
                summary = "Опишите ваше настроение, любимые жанры или сюжет — и ИИ подберёт фильмы.",
                recommendations = emptyList(),
                usedModelLabel = model.title
            )
        }

        if (model == AiModelOption.GEMINI_FLASH && geminiApiKey.isNotBlank()) {
            val cloudResult = runCatching {
                requestGeminiRecommendations(
                    prompt = cleanPrompt,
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

        recommendWithSemanticEngine(
            prompt = cleanPrompt,
            watchedMovies = watchedMovies,
            likedMovies = likedMovies,
            labelSuffix = fallbackNote
        )
    }

    internal suspend fun recommendWithSemanticEngine(
        prompt: String,
        watchedMovies: List<CatalogMovie>,
        likedMovies: List<CatalogMovie>,
        labelSuffix: String = ""
    ): AiAdvisorResult {
        val lower = prompt.lowercase()
        val watchedIds = watchedMovies.map { it.kpId }.toSet()
        val likedGenres = likedMovies.flatMap { it.genres }.map { it.lowercase() }.toSet()

        val wantsSeries = SERIES_HINTS.any { lower.contains(it) }
        val wantsFilm = FILM_HINTS.any { lower.contains(it) }
        val wantsFresh = FRESH_HINTS.any { lower.contains(it) }
        val wantsClassic = CLASSIC_HINTS.any { lower.contains(it) }

        val matchedConcepts = SEMANTIC_CONCEPTS.filter { concept ->
            concept.triggers.any { trigger -> lower.contains(trigger) }
        }

        val targetGenres = matchedConcepts.flatMap { it.genres }.toSet()
        val preferredIds = matchedConcepts.flatMap { it.boostIds }.toSet()
        val conceptLabels = matchedConcepts.map { it.label }.distinct().take(3)

        // Score internal catalog semantically
        val scoredCurated = catalogRepository.getAllCuratedMovies().map { movie ->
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
        val seenIds = topCurated.map { it.movie.kpId }.toMutableSet()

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
        apiKey: String,
        watchedMovies: List<CatalogMovie>,
        likedMovies: List<CatalogMovie>
    ): AiAdvisorResult? {
        val likedText = likedMovies.take(6).joinToString(", ") { it.title }.ifBlank { "пока нет" }
        val watchedText = watchedMovies.take(10).joinToString(", ") { it.title }.ifBlank { "пока нет" }

        val systemInstruction = """
            Ты — ИИ-киносоветник в российском приложении-кинотеатре.
            Подбери 5 реальных фильмов или сериалов, которые идеально подходят под описание интересов пользователя.
            Избегай фильмов из списка уже просмотренных.
            Учитывай понравившиеся фильмы пользователя: $likedText.
            Уже просмотренные (не предлагай их): $watchedText.
            Ответь СТРОГО валидным JSON без лишнего текста:
            {
              "summary": "Короткий живой комментарий на русском (1-2 предложения)",
              "movies": [
                {"title": "Русское название фильма", "year": 2014, "matchPercent": 95, "reason": "Почему подходит (до 8 слов)"}
              ]
            }
        """.trimIndent()

        val payloadMap = mapOf(
            "contents" to listOf(
                mapOf(
                    "role" to "user",
                    "parts" to listOf(
                        mapOf("text" to "$systemInstruction\n\nЗапрос пользователя: $prompt")
                    )
                )
            ),
            "generationConfig" to mapOf(
                "temperature" to 0.7,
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
            if (matchedMovie.kpId in watchedIds) continue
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

    companion object {
        private val SERIES_HINTS = listOf("сериал", "сезон", "серий", "шоу", "на выходные", "долгий")
        private val FILM_HINTS = listOf("фильм", "полнометраж", "на один вечер", "кино на вечер")
        private val FRESH_HINTS = listOf("нов", "свеж", "современн", "2023", "2024", "2025", "последн")
        private val CLASSIC_HINTS = listOf("классик", "культов", "старый", "90-х", "легендарн")

        private val STOP_WORDS = setOf(
            "хочу", "посмотреть", "посоветуй", "подбери", "что-нибудь", "фильм", "фильмы",
            "кино", "сериал", "сериалы", "очень", "просто", "вечер", "такой", "чтобы", "меня"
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
