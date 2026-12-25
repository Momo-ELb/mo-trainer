package be.motrainer.app.progress

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** La progression dans une vraie base Room (en mémoire). */
@RunWith(AndroidJUnit4::class)
class ProgressRepositoryTest {
    private lateinit var database: ProgressDatabase
    private lateinit var repository: ProgressRepository
    private var now = 1_000L

    @Before
    fun open() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ProgressDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProgressRepository(database.answerDao()) { now }
    }

    @After
    fun close() {
        database.close()
    }

    @Test
    fun `nothing is recorded before the first answer`() = runBlocking {
        assertTrue(repository.answers().first().isEmpty())
        assertTrue(repository.answersOf("WO").isEmpty())
    }

    @Test
    fun `an answer is kept with its theme, its choice and its time`() = runBlocking {
        repository.record("WO", "WO-001", chosenOptionId = "b", correct = true)

        val saved = repository.answersOf("WO").single()
        assertEquals(AnswerEntity("WO-001", "WO", "b", correct = true, answeredAt = 1_000L), saved)
    }

    @Test
    fun `answering a question again replaces the earlier answer`() = runBlocking {
        repository.record("WO", "WO-001", chosenOptionId = "a", correct = false)
        now = 2_000L
        repository.record("WO", "WO-001", chosenOptionId = "b", correct = true)

        val saved = repository.answersOf("WO").single()
        assertEquals("b", saved.chosenOptionId)
        assertTrue(saved.correct)
        assertEquals(2_000L, saved.answeredAt)
    }

    @Test
    fun `answers are read theme by theme`() = runBlocking {
        repository.record("WO", "WO-001", "b", correct = true)
        repository.record("WO", "WO-002", "a", correct = false)
        repository.record("GH", "GH-001", "c", correct = true)

        assertEquals(setOf("WO-001", "WO-002"), repository.answersOf("WO").map { it.questionId }.toSet())
        assertEquals(listOf("GH-001"), repository.answersOf("GH").map { it.questionId })
        assertEquals(3, repository.answers().first().size)
    }

    @Test
    fun `restarting a theme clears that theme only`() = runBlocking {
        repository.record("WO", "WO-001", "b", correct = true)
        repository.record("GH", "GH-001", "c", correct = false)

        repository.restart("WO")

        assertTrue(repository.answersOf("WO").isEmpty())
        val kept = repository.answersOf("GH").single()
        assertEquals("GH-001", kept.questionId)
        assertFalse(kept.correct)
    }
}
