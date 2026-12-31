package com.imnotseyren.automaticquiz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionTextParserTest {
    @Test
    fun parsesStandardLetteredChoices() {
        val parsed = QuestionTextParser.parse(
            "Which planet is known as the Red Planet?\nA. Earth\nB. Mars\nC. Venus\nD. Jupiter"
        )
        assertTrue(parsed.first.contains("Which planet"))
        assertEquals("Earth", parsed.second["A"])
        assertEquals("Mars", parsed.second["B"])
        assertEquals("Venus", parsed.second["C"])
        assertEquals("Jupiter", parsed.second["D"])
    }

    @Test
    fun joinsWrappedChoiceLines() {
        val parsed = QuestionTextParser.parse(
            "Choose the correct statement.\nA) First line of the answer\ncontinues on a second line\nB) Another answer"
        )
        assertEquals("First line of the answer continues on a second line", parsed.second["A"])
        assertEquals("Another answer", parsed.second["B"])
    }

    @Test
    fun recognizesParenthesizedChoiceLabels() {
        val parsed = QuestionTextParser.parse(
            "A question\n(A) First option\n(B) Second option"
        )
        assertEquals("First option", parsed.second["A"])
        assertEquals("Second option", parsed.second["B"])
    }

    @Test
    fun keepsQuestionTextBeforeChoicesAndIgnoresBlankLines() {
        val parsed = QuestionTextParser.parse(
            "Question first line\nQuestion second line\n\nA. One\n\nB. Two"
        )
        assertEquals("Question first line\nQuestion second line", parsed.first)
        assertEquals(2, parsed.second.size)
    }
    @Test
    fun acceptsLowercaseColonAndDashLabels() {
        val parsed = QuestionTextParser.parse(
            "Pick the answer.\na: Alpha\nb- Beta\nc: Gamma"
        )
        assertEquals("Alpha", parsed.second["A"])
        assertEquals("Beta", parsed.second["B"])
        assertEquals("Gamma", parsed.second["C"])
    }

    @Test
    fun doesNotTreatInlineLettersAsChoiceLabels() {
        val parsed = QuestionTextParser.parse(
            "What does A represent in this sentence? The answer is not listed."
        )
        assertTrue(parsed.second.isEmpty())
        assertTrue(parsed.first.startsWith("What does A"))
    }

    @Test
    fun enforcesQuestionAndChoiceLengthLimits() {
        val longQuestion = "Q".repeat(7000)
        val longChoice = "X".repeat(1400)
        val parsed = QuestionTextParser.parse(
            "$longQuestion\nA. $longChoice\nB. Valid"
        )
        assertEquals(6000, parsed.first.length)
        assertEquals(1000, parsed.second["A"]?.length)
        assertEquals("Valid", parsed.second["B"])
    }

    @Test
    fun duplicateChoiceLabelUsesLastRecognizedValue() {
        val parsed = QuestionTextParser.parse(
            "Question\nA. First\nB. Second\nA. Replacement"
        )
        assertEquals("Replacement", parsed.second["A"])
        assertEquals("Second", parsed.second["B"])
    }

}
