package `in`.cloudignite.placeverify.core.common

import java.util.Locale

object SearchTokenizer {
    private const val MAX_KEYWORDS = 30

    /**
     * Generates up to 30 lowercase search tokens from company name, role, and location.
     */
    fun generateKeywords(
        companyName: String,
        role: String,
        location: String? = null
    ): List<String> {
        val combined = listOfNotNull(companyName, role, location).joinToString(" ")
        val words = combined
            .lowercase(Locale.ROOT)
            .split(Regex("""[^a-z0-9+#.]+"""))
            .map { it.trim().trim('.') }
            .filter { it.length >= 2 }

        val result = linkedSetOf<String>()
        val companyLower = companyName.trim().lowercase(Locale.ROOT)
        if (companyLower.length in 2..60) {
            result.add(companyLower)
        }
        for (word in words) {
            if (result.size >= MAX_KEYWORDS) break
            result.add(word)
            // Add 3-char and 4-char prefixes for fast prefix matching via array-contains
            if (word.length >= 4 && result.size < MAX_KEYWORDS) {
                result.add(word.substring(0, 3))
            }
            if (word.length >= 5 && result.size < MAX_KEYWORDS) {
                result.add(word.substring(0, 4))
            }
        }
        return result.take(MAX_KEYWORDS)
    }

    fun tokenizeQuery(query: String): List<String> {
        return query
            .lowercase(Locale.ROOT)
            .split(Regex("""[^a-z0-9+#.]+"""))
            .map { it.trim().trim('.') }
            .filter { it.length >= 2 }
            .distinct()
    }
}
