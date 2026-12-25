package be.motrainer.app.ui.quiz

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import be.motrainer.app.FakeAnswerDao
import be.motrainer.app.FakePackSource
import be.motrainer.app.InMemoryPreferences
import be.motrainer.app.TestJson
import be.motrainer.app.content.ContentRepository
import be.motrainer.app.pack
import be.motrainer.app.progress.ProgressRepository
import be.motrainer.app.question
import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.settings.SettingsRepository
import be.motrainer.app.study.StudyRepository
import be.motrainer.app.theme
import be.motrainer.app.ui.Routes
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Le déroulé d'un quiz, avec de vrais dépôts branchés sur des doublures en mémoire. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class QuizViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val dao = FakeAnswerDao()
    private val settings = SettingsRepository(InMemoryPreferences())
    private val answers = mapOf("Q1" to "a", "Q2" to "b", "Q3" to "c")
    private val content = ContentRepository(
        FakePackSource(
            listOf("nl", "fr").map { language ->
                pack(
                    language,
                    listOf(theme("T", 1, answers.map { (id, answer) -> question(id, answer, prefix = language) }, prefix = language)),
                )
            },
        ),
        TestJson,
        dispatcher,
    )
    private val progress = ProgressRepository(dao) { 42L }
    private val study = StudyRepository(settings, content, progress)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        runBlocking { settings.setLanguage(AppLanguage.French) }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun quiz(themeId: String = "T", seed: Int = 7) =
        QuizViewModel(SavedStateHandle(mapOf(Routes.THEME_ID to themeId)), study, content, progress, Random(seed))

    private fun QuizViewModel.question() = state.value as QuizUiState.Question

    private fun QuizViewModel.answerRight() {
        select(answers.getValue(question().questionId))
        validate()
    }

    private fun QuizViewModel.answerWrong() {
        val right = answers.getValue(question().questionId)
        select(question().options.first { it.id != right }.id)
        validate()
    }

    @Test
    fun `the quiz opens on the first question, in the language of the app`() {
        val question = quiz().question()

        assertEquals(1, question.position)
        assertEquals(3, question.total)
        assertEquals("fr thema T", question.themeTitle)
        assertEquals("fr vraag ${question.questionId}", question.prompt)
        assertEquals(AppLanguage.French, question.shownLanguage)
        assertNull(question.selectedId)
        assertNull(question.correction)
    }

    @Test
    fun `the three answers carry the letters A, B, C in the order shown`() {
        val question = quiz().question()

        assertEquals(listOf("A", "B", "C"), question.options.map { it.letter })
        assertEquals(setOf("a", "b", "c"), question.options.map { it.id }.toSet())
        assertTrue(question.options.all { it.text == "fr antwoord ${question.questionId}-${it.id}" })
    }

    @Test
    fun `the question can be read in Dutch and back, without changing the question`() {
        val quiz = quiz()
        val french = quiz.question()
        assertEquals(listOf(AppLanguage.French, AppLanguage.Dutch), french.languages)

        quiz.showIn(AppLanguage.Dutch)
        val dutch = quiz.question()

        assertEquals(french.questionId, dutch.questionId)
        assertEquals("nl vraag ${french.questionId}", dutch.prompt)
        assertEquals(french.options.map { it.id to it.letter }, dutch.options.map { it.id to it.letter })
        assertTrue(dutch.options.all { it.text.startsWith("nl antwoord") })

        quiz.showIn(AppLanguage.French)
        assertEquals(french, quiz.question())
    }

    @Test
    fun `an app in Dutch offers no second language`() {
        runBlocking { settings.setLanguage(AppLanguage.Dutch) }

        val question = quiz().question()

        assertEquals(listOf(AppLanguage.Dutch), question.languages)
        assertTrue(question.prompt.startsWith("nl vraag"))
    }

    @Test
    fun `nothing is validated without a chosen answer`() {
        val quiz = quiz()

        quiz.validate()

        assertNull(quiz.question().correction)
        assertTrue(runBlocking { progress.answersOf("T") }.isEmpty())
    }

    @Test
    fun `a right answer is confirmed, explained and recorded`() {
        val quiz = quiz()
        val id = quiz.question().questionId

        quiz.answerRight()

        val correction = quiz.question().correction!!
        assertTrue(correction.correct)
        assertEquals(2, correction.remaining)
        assertEquals("fr uitleg $id", correction.explanation)
        assertTrue(correction.sources.isNotEmpty())
        val saved = runBlocking { progress.answersOf("T") }.single()
        assertEquals(id, saved.questionId)
        assertTrue(saved.correct)
        assertEquals(42L, saved.answeredAt)
    }

    @Test
    fun `a wrong answer shows the letter of the right one and is recorded as wrong`() {
        val quiz = quiz()
        val before = quiz.question()
        val right = answers.getValue(before.questionId)

        quiz.answerWrong()

        val correction = quiz.question().correction!!
        assertFalse(correction.correct)
        assertEquals(right, correction.answerId)
        assertEquals(before.options.first { it.id == right }.letter, correction.answerLetter)
        assertFalse(runBlocking { progress.answersOf("T") }.single().correct)
    }

    @Test
    fun `the explanation follows the language shown`() {
        val quiz = quiz()
        quiz.answerRight()

        quiz.showIn(AppLanguage.Dutch)

        assertTrue(quiz.question().correction!!.explanation.startsWith("nl uitleg"))
    }

    @Test
    fun `an answer cannot be changed after validation`() {
        val quiz = quiz()
        quiz.answerRight()
        val chosen = quiz.question().selectedId

        quiz.select(quiz.question().options.first { it.id != chosen }.id)
        quiz.validate()

        assertEquals(chosen, quiz.question().selectedId)
        assertEquals(1, runBlocking { progress.answersOf("T") }.size)
    }

    @Test
    fun `the next question comes only after the correction`() {
        val quiz = quiz()
        val first = quiz.question().questionId

        quiz.next()
        assertEquals(first, quiz.question().questionId)

        quiz.answerRight()
        quiz.next()

        val second = quiz.question()
        assertNotEquals(first, second.questionId)
        assertEquals(2, second.position)
        assertNull(second.selectedId)
        assertNull(second.correction)
    }

    @Test
    fun `after the last question the quiz is finished and every answer is recorded`() {
        val quiz = quiz()

        repeat(3) { round ->
            quiz.answerRight()
            assertEquals(2 - round, quiz.question().correction!!.remaining)
            quiz.next()
        }

        assertEquals(QuizUiState.Finished("T"), quiz.state.value)
        assertEquals(answers.keys, runBlocking { progress.answersOf("T") }.map { it.questionId }.toSet())
    }

    @Test
    fun `a quiz left halfway resumes after the answered questions`() {
        val first = quiz()
        val answered = first.question().questionId
        first.answerRight()

        val resumed = quiz(seed = 99).question()

        assertEquals(2, resumed.position)
        assertEquals(3, resumed.total)
        assertNotEquals(answered, resumed.questionId)
    }

    @Test
    fun `a finished theme goes straight to the result`() {
        runBlocking { answers.forEach { (id, answer) -> progress.record("T", id, answer, correct = true) } }

        assertEquals(QuizUiState.Finished("T"), quiz().state.value)
    }

    @Test
    fun `an unknown theme shows an error instead of an empty quiz`() {
        assertEquals(QuizUiState.Error, quiz(themeId = "ZZ").state.value)
    }
}
