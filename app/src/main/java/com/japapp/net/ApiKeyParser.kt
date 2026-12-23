package com.japapp.net

/**
 * Extracts a Mistral API key from OCR text. The user always reviews the result in the app before
 * it is verified and saved, so OCR ambiguities can be corrected manually.
 */
object ApiKeyParser {
    private val prefixedPattern = Regex("(?i)mstrl[_\\-]?[A-Za-z0-9_\\-]{16,}")
    private val tokenPattern = Regex("[A-Za-z0-9_\\-]{20,}")
    private val whitespace = Regex("\\s+")
    private val trailingPunctuation = charArrayOf(
        '.', ',', ';', ':', '"', '\'', ')', ']', '}', '|', '<', '>', '。', '、',
    )

    fun extractKey(rawText: String): String? {
        if (rawText.isBlank()) return null
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        // 1. Prefer a key that appears on a single line (spaces inside the line are ignored).
        val lineCandidates = lines.mapNotNull { line ->
            normalizeCandidate(prefixedPattern.find(line.replace(whitespace, ""))?.value)
        }.filter { it.length >= MIN_BODY + PREFIX.length }

        if (lineCandidates.isNotEmpty()) {
            return lineCandidates.maxByOrNull { it.length }
        }

        // 2. Handle keys wrapped across up to three consecutive lines.
        val joinedCandidates = mutableListOf<String>()
        for (index in lines.indices) {
            for (span in 1..3) {
                if (index + span > lines.size) break
                val compact = lines.subList(index, index + span).joinToString("").replace(whitespace, "")
                normalizeCandidate(prefixedPattern.find(compact)?.value)?.let { candidate ->
                    if (candidate.length >= MIN_BODY + PREFIX.length) joinedCandidates.add(candidate)
                }
            }
        }
        if (joinedCandidates.isNotEmpty()) {
            return joinedCandidates.maxByOrNull { it.length }
        }

        // 3. Fallback: longest token-like OCR token without a recognizable prefix.
        return tokenPattern.findAll(rawText)
            .map { it.value.trimEnd(*trailingPunctuation) }
            .filter { it.length >= 20 }
            .maxByOrNull { it.length }
    }

    private fun normalizeCandidate(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val match = prefixedPattern.find(raw)?.value ?: return null
        val trimmed = match.trimEnd(*trailingPunctuation)
        if (trimmed.length <= PREFIX_WORD.length) return null
        val body = trimmed.substring(PREFIX_WORD.length).trimStart('_', '-').trimEnd(*trailingPunctuation)
        if (body.length < MIN_BODY) return null
        return PREFIX + body
    }

    private const val PREFIX_WORD = "mstrl"
    private const val PREFIX = "mstrl_"
    private const val MIN_BODY = 16
}
