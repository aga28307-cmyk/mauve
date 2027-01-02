package com.example.kinopoisk.domain

import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.MovieCastMember
import kotlin.math.min

/**
 * Smart client-side search preprocessor (#7):
 * 1. Inline filter grammar: `год:2010-2024`, `рейтинг:8.5+`, `жанр:фантастика`,
 *    `страна:япония`, `тип:сериал` (both Russian and English keys).
 * 2. Automatic QWERTY <-> ЙЦУКЕН layout correction (`bynthcntkkfh` -> `интерстеллар`).
 * 3. Fuzzy matching (Damerau–Levenshtein) across title, originalTitle, genres, and cast.
 */
data class ParsedSearchQuery(
    val raw: String,
    val freeText: String,
    val swappedLayoutText: String,
    val yearMin: Int? = null,
    val yearMax: Int? = null,
    val minRating: Double? = null,
    val genre: String? = null,
    val country: String? = null,
    val mediaType: MediaType? = null
) {
    val hasInlineFilters: Boolean
        get() = yearMin != null || yearMax != null || minRating != null ||
            genre != null || country != null || mediaType != null
}

object SmartSearchEngine {

    private val EN_TO_RU: Map<Char, Char> = mapOf(
        'q' to 'й', 'w' to 'ц', 'e' to 'у', 'r' to 'к', 't' to 'е', 'y' to 'н',
        'u' to 'г', 'i' to 'ш', 'o' to 'щ', 'p' to 'з', '[' to 'х', ']' to 'ъ',
        'a' to 'ф', 's' to 'ы', 'd' to 'в', 'f' to 'а', 'g' to 'п', 'h' to 'р',
        'j' to 'о', 'k' to 'л', 'l' to 'д', ';' to 'ж', '\'' to 'э', 'z' to 'я',
        'x' to 'ч', 'c' to 'с', 'v' to 'м', 'b' to 'и', 'n' to 'т', 'm' to 'ь',
        ',' to 'б', '.' to 'ю', '`' to 'ё'
    )

    private val RU_TO_EN: Map<Char, Char> = EN_TO_RU.entries.associate { (k, v) -> v to k }

    private val INLINE_TOKEN_REGEX = Regex(
        """(?i)(?:^|\s)(год|year|рейтинг|rating|жанр|genre|страна|country|тип|type):([^\s]+)"""
    )

    fun swapKeyboardLayout(input: String): String {
        if (input.isBlank()) return ""
        val lower = input.lowercase()
        val hasCyrillic = lower.any { it in 'а'..'я' || it == 'ё' }
        val table = if (hasCyrillic) RU_TO_EN else EN_TO_RU
        return buildString(lower.length) {
            for (ch in lower) {
                append(table[ch] ?: ch)
            }
        }
    }

    fun parseQuery(rawQuery: String): ParsedSearchQuery {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            return ParsedSearchQuery(raw = "", freeText = "", swappedLayoutText = "")
        }

        var yearMin: Int? = null
        var yearMax: Int? = null
        var minRating: Double? = null
        var genre: String? = null
        var country: String? = null
        var mediaType: MediaType? = null

        val stripped = INLINE_TOKEN_REGEX.replace(trimmed) { match ->
            val key = match.groupValues[1].lowercase()
            val value = match.groupValues[2].trim()
            when (key) {
                "год", "year" -> {
                    val rangeParts = value.split('-', '–')
                    if (rangeParts.size == 2) {
                        val a = rangeParts[0].toIntOrNull()
                        val b = rangeParts[1].toIntOrNull()
                        if (a != null && a in 1900..2100) yearMin = a
                        if (b != null && b in 1900..2100) yearMax = b
                    } else if (value.endsWith("+")) {
                        val a = value.dropLast(1).toIntOrNull()
                        if (a != null && a in 1900..2100) yearMin = a
                    } else {
                        val exact = value.toIntOrNull()
                        if (exact != null && exact in 1900..2100) {
                            yearMin = exact
                            yearMax = exact
                        }
                    }
                }
                "рейтинг", "rating" -> {
                    val cleaned = value.trimEnd('+').replace(',', '.')
                    cleaned.toDoubleOrNull()?.takeIf { it in 0.1..10.0 }?.let { minRating = it }
                }
                "жанр", "genre" -> {
                    val cleaned = value.replace('_', ' ').trim()
                    if (cleaned.isNotBlank()) genre = cleaned.lowercase()
                }
                "страна", "country" -> {
                    val cleaned = value.replace('_', ' ').trim()
                    if (cleaned.isNotBlank()) country = cleaned.lowercase()
                }
                "тип", "type" -> {
                    val v = value.lowercase()
                    mediaType = when {
                        v.startsWith("сер") || v.startsWith("ser") || v == "tv" -> MediaType.SERIES
                        v.startsWith("фил") || v.startsWith("fil") || v == "movie" -> MediaType.FILM
                        else -> mediaType
                    }
                }
            }
            ""
        }.replace(Regex("\\s+"), " ").trim()

        val swapped = swapKeyboardLayout(stripped)
        return ParsedSearchQuery(
            raw = trimmed,
            freeText = stripped,
            swappedLayoutText = if (swapped.equals(stripped, ignoreCase = true)) "" else swapped,
            yearMin = yearMin,
            yearMax = yearMax,
            minRating = minRating,
            genre = genre,
            country = country,
            mediaType = mediaType
        )
    }

    fun matchesInlineFilters(movie: CatalogMovie, parsed: ParsedSearchQuery): Boolean {
        if (!parsed.hasInlineFilters) return true
        parsed.yearMin?.let { minY -> if (movie.year in 1 until minY || movie.year == 0) return false }
        parsed.yearMax?.let { maxY -> if (movie.year > maxY || movie.year == 0) return false }
        parsed.minRating?.let { minR -> if (movie.ratingKp < minR) return false }
        parsed.mediaType?.let { mt -> if (movie.mediaType != mt) return false }
        parsed.genre?.let { g ->
            val gSwap = swapKeyboardLayout(g)
            val hit = movie.genres.any {
                val lower = it.lowercase()
                lower.contains(g) || (gSwap.isNotBlank() && lower.contains(gSwap))
            }
            if (!hit) return false
        }
        parsed.country?.let { c ->
            val cSwap = swapKeyboardLayout(c)
            val lower = movie.country.lowercase()
            if (!lower.contains(c) && !(cSwap.isNotBlank() && lower.contains(cSwap))) return false
        }
        return true
    }

    /**
     * Picks the best query string to send to Kinopoisk Suggest V2:
     * if the user accidentally typed Russian on an English keyboard (e.g. `bynthcntkkfh`),
     * automatically substitutes the Cyrillic equivalent (`интерстеллар`).
     */
    fun effectiveOnlineQuery(parsed: ParsedSearchQuery): String {
        val text = parsed.freeText
        if (text.length < 2) return ""
        if (looksLikeMistypedRussianOnLatin(text)) {
            return parsed.swappedLayoutText.ifBlank { text }
        }
        return text
    }

    fun looksLikeMistypedRussianOnLatin(text: String): Boolean {
        val lower = text.lowercase()
        val hasCyrillic = lower.any { it in 'а'..'я' || it == 'ё' }
        if (hasCyrillic) return false
        // Punctuation inside words (`;`, `'`, `[`, `]`, `,`, `.`) is a strong Russian-on-QWERTY signal (ж, э, х, ъ, б, ю)
        if (Regex("[a-z][;'\\[\\],.][a-z]|[;'\\[\\]][a-z]{2,}").containsMatchIn(lower)) return true
        val letters = lower.filter { it in 'a'..'z' }
        if (letters.length < 4) return false
        val enVowels = letters.count { it in "aeiouy" }
        val swapped = swapKeyboardLayout(lower)
        val ruVowels = swapped.count { it in "аеёиоуыэюя" }
        return enVowels == 0 && ruVowels >= 1 ||
            (letters.length >= 6 && enVowels.toDouble() / letters.length < 0.14 && ruVowels.toDouble() / letters.length >= 0.25)
    }

    fun filterAndRank(
        movies: List<CatalogMovie>,
        parsed: ParsedSearchQuery,
        castLookup: (String) -> List<MovieCastMember> = { emptyList() }
    ): List<CatalogMovie> {
        val free = parsed.freeText.lowercase()
        val swapped = parsed.swappedLayoutText.lowercase()

        if (free.isEmpty()) {
            return if (parsed.hasInlineFilters) {
                movies.filter { matchesInlineFilters(it, parsed) }
            } else {
                movies
            }
        }

        val scored = ArrayList<Pair<CatalogMovie, Int>>(movies.size)
        for (movie in movies) {
            if (!matchesInlineFilters(movie, parsed)) continue
            val s = scoreMovie(movie, free, swapped, castLookup(movie.kpId))
            if (s > 0) scored.add(movie to s)
        }
        return scored
            .sortedWith(compareByDescending<Pair<CatalogMovie, Int>> { it.second }.thenByDescending { it.first.ratingKp })
            .map { it.first }
    }

    private fun scoreMovie(
        movie: CatalogMovie,
        q: String,
        swapped: String,
        extraCast: List<MovieCastMember>
    ): Int {
        if (movie.kpId == q) return 1000
        val title = movie.title.lowercase()
        val orig = movie.originalTitle.lowercase()
        val cast = if (movie.cast.isNotEmpty()) movie.cast else extraCast

        var best = 0
        best = maxOf(best, matchField(title, q, exactBonus = 300, prefixBonus = 220, containsBonus = 150))
        best = maxOf(best, matchField(orig, q, exactBonus = 280, prefixBonus = 200, containsBonus = 135))
        if (swapped.isNotBlank()) {
            best = maxOf(best, matchField(title, swapped, exactBonus = 290, prefixBonus = 210, containsBonus = 145))
            best = maxOf(best, matchField(orig, swapped, exactBonus = 260, prefixBonus = 185, containsBonus = 125))
        }

        // Genres & country
        for (g in movie.genres) {
            val gl = g.lowercase()
            if (gl.contains(q) || (swapped.isNotBlank() && gl.contains(swapped))) {
                best = maxOf(best, 90)
            }
        }

        // Actor / director / character name search
        for (member in cast) {
            val nameL = member.name.lowercase()
            val roleL = member.role.lowercase()
            if (nameL.contains(q) || (swapped.isNotBlank() && nameL.contains(swapped))) {
                best = maxOf(best, 140)
            } else if (roleL.isNotBlank() && (roleL.contains(q) || (swapped.isNotBlank() && roleL.contains(swapped)))) {
                best = maxOf(best, 105)
            }
        }

        // Fuzzy typo tolerance (Damerau–Levenshtein) on title words for queries >= 4 chars
        if (best == 0 && q.length >= 4) {
            val maxDist = if (q.length >= 7) 2 else 1
            val candidates = buildList {
                add(title)
                if (orig.isNotBlank()) add(orig)
                addAll(title.split(' ', '-', ':', '«', '»').filter { it.length >= 4 })
                for (member in cast) {
                    addAll(member.name.lowercase().split(' ').filter { it.length >= 4 })
                }
            }
            for (term in candidates) {
                if (kotlin.math.abs(term.length - q.length) <= maxDist) {
                    val d = damerauLevenshtein(q, term)
                    if (d <= maxDist) {
                        best = maxOf(best, 110 - d * 25)
                    }
                }
                if (swapped.length >= 4 && kotlin.math.abs(term.length - swapped.length) <= maxDist) {
                    val d = damerauLevenshtein(swapped, term)
                    if (d <= maxDist) {
                        best = maxOf(best, 105 - d * 25)
                    }
                }
            }
        }

        return best
    }

    private fun matchField(
        field: String,
        q: String,
        exactBonus: Int,
        prefixBonus: Int,
        containsBonus: Int
    ): Int {
        if (field.isBlank() || q.isBlank()) return 0
        return when {
            field == q -> exactBonus
            field.startsWith(q) -> prefixBonus
            field.contains(q) -> containsBonus
            else -> 0
        }
    }

    internal fun damerauLevenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        if (m == 0) return n
        if (n == 0) return m
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in 0..m) dp[i][0] = i
        for (j in 0..n) dp[0][j] = j
        for (i in 1..m) {
            for (j in 1..n) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var v = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    v = min(v, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = v
            }
        }
        return dp[m][n]
    }
}
