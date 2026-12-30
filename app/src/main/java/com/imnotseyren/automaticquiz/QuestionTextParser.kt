package com.imnotseyren.automaticquiz

import java.util.regex.Pattern

internal object QuestionTextParser {
    private val optionPattern = Pattern.compile(
        "^\\s*(?:\\(([A-D])\\)|([A-D])\\s*[).:\\-])\\s*(.*)$",
        Pattern.CASE_INSENSITIVE
    )

    fun parse(raw: String): Pair<String, Map<String, String>> {
        val choices = linkedMapOf<String, String>()
        val questionLines = mutableListOf<String>()
        var currentChoice: String? = null

        for (rawLine in raw.lines()) {
            val line = rawLine.trim()
            val match = optionPattern.matcher(line)
            if (match.matches()) {
                val letter = (match.group(1) ?: match.group(2)).uppercase()
                currentChoice = letter
                choices[letter] = match.group(3).trim().take(1000)
            } else if (currentChoice != null && line.isNotBlank()) {
                // OCR commonly wraps long choices onto the following line.
                choices[currentChoice] = listOf(choices[currentChoice].orEmpty(), line)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .take(1000)
            } else if (line.isNotBlank()) {
                questionLines.add(line)
            }
        }

        return questionLines.joinToString("\\n").take(6000) to choices
    }
}
