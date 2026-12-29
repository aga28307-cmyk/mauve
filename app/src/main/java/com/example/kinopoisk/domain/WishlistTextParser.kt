package com.example.kinopoisk.domain

object WishlistTextParser {

    private val LEADING_NOISE_REGEX = Regex(
        pattern = "^\\s*(?:\\[[ xX✓✔]?]|☐|☑|✅|✔|✓|•|▪|▫|◦|○|●|—|–|-|\\*|#?\\d{1,3}[.)\\-:]|\\d{1,3}\\s+[-–—])\\s*"
    )
    private val TRAILING_RATING_REGEX = Regex("\\s+[★⭐]?\\s*\\d[.,]\\d\\s*$")
    private val TRAILING_YEAR_REGEX = Regex("\\s*[\\[(]?(19\\d{2}|20\\d{2})(?:\\s*[-–]\\s*(?:19\\d{2}|20\\d{2}|\\.\\.\\.))?[\\])]?\\s*$")
    private val TRAILING_META_REGEX = Regex("\\s*[-–—|•]\\s*(?:фильм|сериал|аниме|мультфильм|сезон.*|смотреть.*|посмотреть.*)\\s*$", RegexOption.IGNORE_CASE)
    private val TIME_ONLY_REGEX = Regex("^\\d{1,2}:\\d{2}(?::\\d{2})?$")
    private val PERCENT_ONLY_REGEX = Regex("^\\d{1,3}\\s*%$")
    private val DATE_ONLY_REGEX = Regex("^\\d{1,2}[./-]\\d{1,2}(?:[./-]\\d{2,4})?$")
    private val URL_OR_DOMAIN_REGEX = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    private val UI_NOISE_WORDS = setOf(
        "назад", "поиск", "отмена", "готово", "удалить", "сохранить", "поделиться",
        "заметки", "список", "список желаний", "фильмы", "сериалы", "посмотреть",
        "избранное", "просмотрено", "меню", "главная", "каталог", "все", "новое",
        "сегодня", "вчера", "редактировать", "изменить", "далее", "добавить",
        "notes", "search", "cancel", "done", "share", "edit", "back", "all",
        "wifi", "wi-fi", "lte", "5g", "4g", "3g", "mts", "beeline", "megafon", "tele2", "t2"
    )

    /**
     * Extracts clean movie/series titles from arbitrary pasted text or OCR output.
     * Preserves Kinopoisk URLs if pasted directly and filters out screenshot UI clutter.
     */
    fun parseEntries(rawInput: String): List<String> {
        if (rawInput.isBlank()) return emptyList()

        val rawLines = rawInput
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split('\n')

        val candidates = mutableListOf<String>()
        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("[Note:", ignoreCase = true) ||
                trimmed.contains("ocr.space", ignoreCase = true)
            ) continue

            // Keep Kinopoisk direct links intact
            if (trimmed.contains("kinopoisk.ru/", ignoreCase = true) ||
                trimmed.contains("kinokino.red/", ignoreCase = true)
            ) {
                val url = URL_OR_DOMAIN_REGEX.find(trimmed)?.value ?: trimmed
                candidates.add(url)
                continue
            }

            // Support semicolon or pipe separated lists, or comma-separated single-line lists
            val splitParts = when {
                trimmed.contains(';') -> trimmed.split(';')
                trimmed.contains('|') -> trimmed.split('|')
                rawLines.size <= 2 && trimmed.count { it == ',' } >= 2 -> trimmed.split(',')
                else -> listOf(trimmed)
            }

            for (part in splitParts) {
                val cleaned = cleanSingleTitle(part)
                if (cleaned != null) {
                    candidates.add(cleaned)
                }
            }
        }

        val seen = LinkedHashSet<String>()
        val result = mutableListOf<String>()
        for (item in candidates) {
            val key = item.lowercase()
            if (seen.add(key)) {
                result.add(item)
            }
        }
        return result
    }

    /**
     * Strips trailing year/rating/media-type annotations for cleaner Kinopoisk search matching.
     */
    fun normalizeForSearch(title: String): String {
        val trimmed = title.trim()
        if (trimmed.contains("kinopoisk.ru/", ignoreCase = true)) return trimmed
        return trimmed
            .replace(TRAILING_META_REGEX, "")
            .replace(TRAILING_RATING_REGEX, "")
            .replace(TRAILING_YEAR_REGEX, "")
            .replace(Regex("[\"'«»]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { trimmed }
    }

    /**
     * Generates fallback query variants for noisy OCR movie titles (e.g. stripping parentheticals,
     * subtitle after colon/dash, or trimming trailing OCR artifacts).
     */
    fun buildSearchVariants(rawTitle: String): List<String> {
        val variants = LinkedHashSet<String>()
        val primary = normalizeForSearch(rawTitle)
        if (primary.length >= 2) variants.add(primary)

        // Strip parenthetical remarks like "(2014, США)" or "(пересмотреть)"
        val noParens = primary.replace(Regex("\\([^)]*\\)"), " ").replace(Regex("\\s+"), " ").trim()
        if (noParens.length >= 2) variants.add(noParens)

        // Strip anything after " - " or " — " or " / " (often original title or user note)
        val beforeDash = noParens.split(Regex("\\s+[-–—/]\\s+")).firstOrNull()?.trim().orEmpty()
        if (beforeDash.length >= 2) variants.add(beforeDash)

        // Also try right side of " / " if left side failed (e.g. "Интерстеллар / Interstellar")
        val slashParts = noParens.split(Regex("\\s*/\\s*"))
        if (slashParts.size == 2) {
            val right = slashParts[1].trim()
            if (right.length >= 2) variants.add(right)
        }

        // Strip subtitle after colon if long (e.g. "Безумный Макс: Дорога ярости")
        val beforeColon = beforeDash.substringBefore(':').trim()
        if (beforeColon.length >= 3 && beforeColon != beforeDash) {
            variants.add(beforeColon)
        }

        return variants.toList()
    }

    private fun cleanSingleTitle(raw: String): String? {
        val initial = raw.trim()
        if (initial.isEmpty()) return null
        if (TIME_ONLY_REGEX.matches(initial)) return null
        if (PERCENT_ONLY_REGEX.matches(initial)) return null
        if (DATE_ONLY_REGEX.matches(initial)) return null

        var text = initial
        repeat(3) {
            val next = text.replace(LEADING_NOISE_REGEX, "").trim()
            if (next == text) return@repeat
            text = next
        }

        text = text.replace(Regex("\\s+"), " ").trim()
        if (text.length < 2) return null

        if (TIME_ONLY_REGEX.matches(text)) return null
        if (PERCENT_ONLY_REGEX.matches(text)) return null
        if (DATE_ONLY_REGEX.matches(text)) return null
        if (text.none { it.isLetter() }) return null
        if (text.length > 90) return null

        val lower = text.lowercase()
        if (lower in UI_NOISE_WORDS) return null

        return text
    }
}
