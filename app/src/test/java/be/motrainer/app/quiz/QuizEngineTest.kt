package be.motrainer.app.quiz

import be.motrainer.app.question
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizEngineTest {
    private val questions = listOf(
        question("Q1", answer = "a"),
        question("Q2", answer = "b"),
        question("Q3", answer = "c"),
        question("Q4", answer = "a"),
    )

    @Test
    fun `a new quiz asks every question of the theme once`() {
        val plan = QuizEngine.plan(questions, answeredIds = emptySet(), random = Random(1))

        assertEquals(setOf("Q1", "Q2", "Q3", "Q4"), plan.map { it.questionId }.toSet())
        assertEquals(4, plan.size)
    }

    @Test
    fun `a resumed quiz skips the questions already answered`() {
        val plan = QuizEngine.plan(questions, answeredIds = setOf("Q1", "Q3"), random = Random(1))

        assertEquals(setOf("Q2", "Q4"), plan.map { it.questionId }.toSet())
    }

    @Test
    fun `nothing is left to ask when the theme is finished`() {
        val plan = QuizEngine.plan(questions, answeredIds = questions.map { it.id }.toSet(), random = Random(1))

        assertTrue(plan.isEmpty())
    }

    @Test
    fun `every question keeps its three answers and its right answer`() {
        repeat(50) { seed ->
            for (item in QuizEngine.plan(questions, emptySet(), Random(seed))) {
                val source = questions.first { it.id == item.questionId }
                assertEquals(setOf("a", "b", "c"), item.optionOrder.toSet())
                assertEquals(3, item.optionOrder.size)
                assertEquals(source.answer, item.answerId)
            }
        }
    }

    @Test
    fun `the order of the answers changes from one quiz to the next`() {
        val orders = (0 until 50).map { seed ->
            QuizEngine.plan(questions.take(1), emptySet(), Random(seed)).single().optionOrder
        }.toSet()

        assertTrue("Les réponses ne sont jamais mélangées", orders.size > 1)
    }

    @Test
    fun `the order of the questions changes from one quiz to the next`() {
        val orders = (0 until 50).map { seed ->
            QuizEngine.plan(questions, emptySet(), Random(seed)).map { it.questionId }
        }.toSet()

        assertTrue("Les questions ne sont jamais mélangées", orders.size > 1)
    }

    @Test
    fun `letters follow the order on screen, not the order in the content file`() {
        val item = QuizItem(questionId = "Q1", optionOrder = listOf("c", "a", "b"), answerId = "a")

        assertEquals("A", item.letterOf("c"))
        assertEquals("B", item.letterOf("a"))
        assertEquals("C", item.letterOf("b"))
        assertEquals("B", item.answerLetter)
    }

    @Test
    fun `an answer that is not one of the options is refused`() {
        val item = QuizItem(questionId = "Q1", optionOrder = listOf("c", "a", "b"), answerId = "a")

        assertThrows(IllegalArgumentException::class.java) { item.letterOf("d") }
    }

    @Test
    fun `only the right answer is correct`() {
        val item = QuizItem(questionId = "Q1", optionOrder = listOf("c", "a", "b"), answerId = "a")

        assertTrue(item.isCorrect("a"))
        assertFalse(item.isCorrect("b"))
        assertFalse(item.isCorrect("c"))
    }

    @Test
    fun `the score counts right answers and lists the wrong ones in theme order`() {
        val score = QuizEngine.score(questions, mapOf("Q4" to "c", "Q1" to "a", "Q2" to "a"))

        assertEquals(4, score.total)
        assertEquals(3, score.answered)
        assertEquals(1, score.correct)
        assertEquals(listOf("Q2", "Q4"), score.wrongQuestionIds)
        assertFalse(score.isComplete)
    }

    @Test
    fun `an answer to a question removed from the content is ignored`() {
        val score = QuizEngine.score(questions, mapOf("Q1" to "a", "OLD-9" to "a"))

        assertEquals(1, score.answered)
        assertEquals(1, score.correct)
    }

    @Test
    fun `the percentage is taken on the whole theme and rounded down`() {
        val threeQuestions = questions.take(3)

        assertEquals(66, QuizEngine.score(threeQuestions, mapOf("Q1" to "a", "Q2" to "b", "Q3" to "a")).percent)
        assertEquals(100, QuizEngine.score(threeQuestions, mapOf("Q1" to "a", "Q2" to "b", "Q3" to "c")).percent)
        assertEquals(33, QuizEngine.score(threeQuestions, mapOf("Q1" to "a")).percent)
        assertEquals(0, QuizEngine.score(emptyList(), emptyMap()).percent)
    }

    @Test
    fun `a theme is complete once every question has an answer`() {
        assertTrue(QuizEngine.score(questions, questions.associate { it.id to "c" }).isComplete)
        assertFalse(QuizEngine.score(emptyList(), emptyMap()).isComplete)
    }
}
