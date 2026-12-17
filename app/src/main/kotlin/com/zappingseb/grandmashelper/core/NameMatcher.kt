package com.zappingseb.grandmashelper.core

import java.text.Normalizer

/**
 * Matches what the speech recognizer heard against the names on the contact cards.
 *
 * Only the configured names can ever be returned. If nothing matches, or if more than one
 * card matches equally well, the result is `null` so the caller can ask again instead of
 * calling the wrong person.
 */
class NameMatcher(names: List<String>) {

    private data class Candidate(val original: String, val normalized: String, val phonetic: String, val words: Int)

    private val candidates: List<Candidate> = names
        .filter { normalize(it).isNotEmpty() }
        .map { name ->
            val words = normalize(name).split(' ').filter { it.isNotEmpty() }
            val joined = words.joinToString("")
            Candidate(name, joined, phoneticKey(joined), words.size)
        }

    /**
     * @param alternatives all recognition hypotheses for one utterance (best first)
     * @return the configured name that was said, or `null` when unclear
     */
    fun match(alternatives: List<String>): String? {
        if (candidates.isEmpty()) return null
        val utterances = alternatives.map { normalize(it).split(' ').filter(String::isNotEmpty) }
            .filter { it.isNotEmpty() }
        if (utterances.isEmpty()) return null

        val scores = candidates.map { candidate ->
            utterances.minOfOrNull { words -> score(candidate, words) } ?: NO_MATCH
        }
        val best = scores.min()
        if (best >= NO_MATCH) return null
        val winners = candidates.indices.filter { scores[it] == best }
        // Two different cards fit equally well (or two cards share a name): do not guess.
        return if (winners.size == 1) candidates[winners.single()].original else null
    }

    fun match(spoken: String): String? = match(listOf(spoken))

    private fun score(candidate: Candidate, words: List<String>): Int {
        var best = NO_MATCH
        val sizes = if (candidate.words > 1) listOf(candidate.words, 1) else listOf(1, 2)
        for (size in sizes) {
            if (size > words.size) continue
            for (start in 0..words.size - size) {
                val window = words.subList(start, start + size)
                val joined = window.joinToString("")
                val s = scoreToken(candidate, joined, fuzzyAllowed = window.none { it in FILLER_WORDS })
                if (s < best) best = s
            }
        }
        return best
    }

    private fun scoreToken(candidate: Candidate, token: String, fuzzyAllowed: Boolean): Int {
        if (token == candidate.normalized) return EXACT
        if (!fuzzyAllowed) return NO_MATCH
        if (phoneticKey(token) == candidate.phonetic) return PHONETIC
        val allowed = allowedDistance(candidate.normalized.length)
        if (allowed == 0) return NO_MATCH
        // A different first sound is almost always a different name ("Hanna" / "Anna" is
        // handled by the exact match winning over the fuzzy one).
        val distance = levenshtein(token, candidate.normalized)
        return if (distance in 1..allowed) FUZZY_BASE + distance else NO_MATCH
    }

    companion object {
        private const val EXACT = 0
        private const val PHONETIC = 1
        private const val FUZZY_BASE = 1
        private const val NO_MATCH = Int.MAX_VALUE

        /** Words people say around the name. They may match a name exactly, but never fuzzily. */
        private val FILLER_WORDS = setOf(
            "ruf", "rufe", "rufen", "anrufen", "anruf", "an", "bitte", "mal", "kann", "kannst", "du",
            "ich", "mochte", "will", "mit", "sprechen", "telefonieren", "die", "den", "der", "das",
            "dem", "und", "oder", "dann", "doch", "jetzt", "bei", "mir", "mich", "meine", "meinen",
            "hallo", "ja", "nein", "nicht", "wahle", "wahlen", "call", "please", "phone", "dial", "the", "my",
        )

        /** How many typos are tolerated for a name of the given length. */
        internal fun allowedDistance(length: Int): Int = when {
            length <= 3 -> 0
            length <= 7 -> 1
            else -> 2
        }

        /** Lowercase, no diacritics, no punctuation, single spaces. */
        fun normalize(input: String): String {
            val lower = input.lowercase().replace("ß", "ss")
            val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD)
            val out = StringBuilder(decomposed.length)
            for (ch in decomposed) {
                when {
                    Character.getType(ch) == Character.NON_SPACING_MARK.toInt() -> Unit
                    ch.isLetterOrDigit() -> out.append(ch)
                    else -> out.append(' ')
                }
            }
            return out.toString().trim().replace(Regex("\\s+"), " ")
        }

        /**
         * A rough sound key for German first names, so that spellings which sound the same
         * ("Katrin"/"Kathrin", "Stefan"/"Stephan", "Maier"/"Meyer") compare equal.
         */
        fun phoneticKey(normalized: String): String {
            var s = normalized.replace(" ", "")
            val rules = listOf(
                "sch" to "s", "ph" to "f", "th" to "t", "ck" to "k", "ch" to "k", "tz" to "z",
                "ae" to "a", "oe" to "o", "ue" to "u", "ie" to "i", "ey" to "ai", "ei" to "ai", "ay" to "ai",
                "y" to "i", "c" to "k", "v" to "f", "w" to "f", "dt" to "t", "z" to "s", "j" to "i",
            )
            for ((from, to) in rules) s = s.replace(from, to)
            // silent h after a vowel ("Hahn", "Sarah")
            s = s.replace(Regex("(?<=[aeiou])h"), "")
            // doubled letters
            val out = StringBuilder()
            for (ch in s) if (out.isEmpty() || out.last() != ch) out.append(ch)
            return out.toString()
        }

        fun levenshtein(a: String, b: String): Int {
            if (a == b) return 0
            if (a.isEmpty()) return b.length
            if (b.isEmpty()) return a.length
            var prev = IntArray(b.length + 1) { it }
            var curr = IntArray(b.length + 1)
            for (i in 1..a.length) {
                curr[0] = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
                }
                val tmp = prev; prev = curr; curr = tmp
            }
            return prev[b.length]
        }
    }
}
