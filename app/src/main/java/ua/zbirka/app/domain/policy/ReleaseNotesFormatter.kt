package ua.zbirka.app.domain.policy

/**
 * Pure Kotlin formatter that cleans GitHub Release Markdown notes (stripping ##, **,
 * horizontal rules, and installation boilerplate) and extracts only the section matching
 * the active app language when bilingual notes are present.
 */
object ReleaseNotesFormatter : DomainPolicy {

    private val headingPrefixRegex = Regex("^#{1,6}\\s*")
    private val bulletPrefixRegex = Regex("^[-*]\\s+")
    private val boldRegex = Regex("\\*\\*(.+?)\\*\\*|__(.+?)__")
    private val italicRegex = Regex("(?<!\\*)\\*(?!\\*)(.+?)(?<!\\*)\\*(?!\\*)")
    private val inlineCodeRegex = Regex("`([^`]+)`")
    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val horizontalRuleRegex = Regex("^[-*_]{3,}\\s*$")

    fun formatForLanguage(rawNotes: String, languageTag: String): String {
        val normalized = rawNotes.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return ""

        val selectedSection = extractLanguageSection(normalized, languageTag)
        val cleanedLines = mutableListOf<String>()

        for (rawLine in selectedSection.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (cleanedLines.isNotEmpty() && cleanedLines.last().isNotEmpty()) {
                    cleanedLines.add("")
                }
                continue
            }
            if (horizontalRuleRegex.matches(trimmed)) continue

            // Stop at generic installation boilerplate sections
            val lower = trimmed.lowercase()
            if (lower.startsWith("###") && (lower.contains("installation") || lower.contains("встановлення"))) {
                break
            }
            if (lower.startsWith("download") && lower.contains(".apk")) {
                continue
            }

            // Skip language header lines like "## 🇺🇦 Українська — ..." or "## 🇬🇧 English — ..."
            if (isLanguageHeadingLine(trimmed)) continue

            val cleaned = cleanInlineMarkdown(trimmed)
            if (cleaned.isNotEmpty()) {
                cleanedLines.add(cleaned)
            }
        }

        while (cleanedLines.isNotEmpty() && cleanedLines.last().isEmpty()) {
            cleanedLines.removeAt(cleanedLines.lastIndex)
        }
        return cleanedLines.joinToString("\n")
    }

    private fun extractLanguageSection(notes: String, languageTag: String): String {
        val wantUkrainian = languageTag.lowercase().startsWith("uk")
        val lines = notes.lines()

        var ukStart = -1
        var enStart = -1
        for (i in lines.indices) {
            val line = lines[i].trim()
            if (!line.startsWith("#")) continue
            val lower = line.lowercase()
            if (ukStart == -1 && (line.contains("🇺🇦") || lower.contains("українськ") || lower.contains("що нового"))) {
                ukStart = i
            } else if (enStart == -1 && (line.contains("🇬🇧") || line.contains("🇺🇸") || lower.contains("english") || lower.contains("what's new"))) {
                enStart = i
            }
        }

        // Only slice if both sections exist
        if (ukStart >= 0 && enStart >= 0) {
            val (startIdx, endIdx) = if (wantUkrainian) {
                if (ukStart < enStart) ukStart to enStart else ukStart to lines.size
            } else {
                if (enStart < ukStart) enStart to ukStart else enStart to lines.size
            }
            return lines.subList(startIdx, endIdx).joinToString("\n")
        }
        return notes
    }

    private fun isLanguageHeadingLine(trimmed: String): Boolean {
        if (!trimmed.startsWith("#")) return false
        val lower = trimmed.lowercase()
        return trimmed.contains("🇺🇦") ||
            trimmed.contains("🇬🇧") ||
            trimmed.contains("🇺🇸") ||
            lower.contains("українськ") ||
            lower.contains("english") ||
            lower.contains("what's new") ||
            lower.contains("що нового")
    }

    private fun cleanInlineMarkdown(line: String): String {
        var text = line
        val isBullet = bulletPrefixRegex.containsMatchIn(text)
        text = headingPrefixRegex.replace(text, "")
        text = bulletPrefixRegex.replace(text, "")
        text = markdownLinkRegex.replace(text, "$1")
        text = boldRegex.replace(text) { m -> m.groupValues[1].ifEmpty { m.groupValues[2] } }
        text = italicRegex.replace(text, "$1")
        text = inlineCodeRegex.replace(text, "$1")
        text = text.trim()
        return if (isBullet && text.isNotEmpty()) "• $text" else text
    }
}
