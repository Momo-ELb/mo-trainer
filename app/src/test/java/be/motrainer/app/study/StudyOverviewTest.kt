package be.motrainer.app.study

import be.motrainer.app.pack
import be.motrainer.app.progress.AnswerEntity
import be.motrainer.app.question
import be.motrainer.app.theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StudyOverviewTest {
    private val content = pack(
        "nl",
        listOf(
            theme("B", order = 2, questions = listOf(question("B1"), question("B2"))),
            theme("A", order = 1, questions = listOf(question("A1"), question("A2"), question("A3"))),
            theme("C", order = 3, questions = listOf(question("C1"))),
        ),
    )

    private fun answer(theme: String, question: String, chosen: String = "a", at: Long = 1) =
        AnswerEntity(question, theme, chosen, correct = chosen == "a", answeredAt = at)

    @Test
    fun `themes are listed in the order of the course`() {
        assertEquals(listOf("A", "B", "C"), overviewOf(content, emptyList()).themes.map { it.themeId })
    }

    @Test
    fun `nothing is started on a first launch`() {
        val overview = overviewOf(content, emptyList())

        assertEquals(0, overview.themesStarted)
        assertEquals(0, overview.questionsAnswered)
        assertEquals(6, overview.questionsTotal)
        assertEquals(0, overview.percentAnswered)
        assertEquals(listOf(ThemeStatus.NotStarted, ThemeStatus.NotStarted, ThemeStatus.NotStarted), overview.themes.map { it.status })
        assertNull(overview.themes.first().lastAnsweredAt)
    }

    @Test
    fun `each theme reports its own progress`() {
        val overview = overviewOf(
            content,
            listOf(answer("A", "A1"), answer("A", "A2", chosen = "b"), answer("C", "C1")),
        )
        val (a, b, c) = overview.themes

        assertEquals(ThemeStatus.InProgress, a.status)
        assertEquals(2, a.answered)
        assertEquals(1, a.correct)
        assertEquals(3, a.total)
        assertEquals(ThemeStatus.NotStarted, b.status)
        assertEquals(ThemeStatus.Done, c.status)
        assertEquals(2, overview.themesStarted)
        assertEquals(3, overview.questionsAnswered)
        assertEquals(50, overview.percentAnswered)
    }

    @Test
    fun `an answer to a question that no longer exists does not count`() {
        val overview = overviewOf(content, listOf(answer("B", "B-OLD", at = 99)))

        assertEquals(ThemeStatus.NotStarted, overview.themes[1].status)
        assertNull(overview.themes[1].lastAnsweredAt)
    }

    @Test
    fun `home suggests the theme worked on last`() {
        val overview = overviewOf(
            content,
            listOf(answer("A", "A1", at = 10), answer("B", "B1", at = 20)),
        )

        assertEquals("B", overview.suggested?.themeId)
    }

    @Test
    fun `home suggests the first theme not started when none is in progress`() {
        val overview = overviewOf(
            content,
            listOf(answer("A", "A1"), answer("A", "A2"), answer("A", "A3")),
        )

        assertEquals("B", overview.suggested?.themeId)
    }

    @Test
    fun `home suggests the first theme on a first launch and when everything is done`() {
        val everything = content.themes.flatMap { theme -> theme.questions.map { answer(theme.id, it.id) } }

        assertEquals("A", overviewOf(content, emptyList()).suggested?.themeId)
        assertEquals("A", overviewOf(content, everything).suggested?.themeId)
    }
}
