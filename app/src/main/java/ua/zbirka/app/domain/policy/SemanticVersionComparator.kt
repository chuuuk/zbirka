package ua.zbirka.app.domain.policy

/**
 * Pure Kotlin semantic version comparison policy for release tags (e.g., "v1.0.1", "1.2.0").
 */
object SemanticVersionComparator {

    fun normalizeVersionName(rawTag: String): String =
        rawTag.trim()
            .removePrefix("v")
            .removePrefix("V")
            .trim()

    fun parseNumericSegments(rawVersion: String): List<Int> {
        val core = normalizeVersionName(rawVersion)
            .substringBefore('-')
            .substringBefore('+')
        if (core.isBlank()) return emptyList()
        return core.split('.')
            .mapNotNull { part -> part.trim().toIntOrNull() }
    }

    fun compare(candidateVersion: String, currentVersion: String): Int {
        val candidateSegments = parseNumericSegments(candidateVersion)
        val currentSegments = parseNumericSegments(currentVersion)
        if (candidateSegments.isEmpty() || currentSegments.isEmpty()) return 0

        val maxLen = maxOf(candidateSegments.size, currentSegments.size)
        for (index in 0 until maxLen) {
            val left = candidateSegments.getOrElse(index) { 0 }
            val right = currentSegments.getOrElse(index) { 0 }
            if (left != right) return left.compareTo(right)
        }
        return 0
    }

    fun isNewerVersion(candidateTag: String, currentVersion: String): Boolean =
        compare(candidateTag, currentVersion) > 0
}
