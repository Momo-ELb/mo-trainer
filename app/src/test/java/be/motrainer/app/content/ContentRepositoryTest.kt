package be.motrainer.app.content

import be.motrainer.app.FakePackSource
import be.motrainer.app.TestJson
import be.motrainer.app.pack
import be.motrainer.app.question
import be.motrainer.app.theme
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class ContentRepositoryTest {
    private val dutch = pack("nl", listOf(theme("A", 1, listOf(question("A1")))))
    private val french = pack("fr", listOf(theme("A", 1, listOf(question("A1", prefix = "fr")), prefix = "fr")))
    private val source = FakePackSource(listOf(dutch, french))

    @Test
    fun `the languages are those of the manifest`() = runTest {
        val repository = ContentRepository(source, TestJson, StandardTestDispatcher(testScheduler))

        assertEquals(listOf("nl", "fr"), repository.languages())
    }

    @Test
    fun `a pack is read in its language`() = runTest {
        val repository = ContentRepository(source, TestJson, StandardTestDispatcher(testScheduler))

        assertEquals("fr vraag A1", repository.pack("fr").themes.single().questions.single().prompt)
        assertEquals("nl thema A", repository.theme("nl", "A")?.title)
        assertNull(repository.theme("nl", "Z"))
    }

    @Test
    fun `a pack is read from storage only once`() = runTest {
        val repository = ContentRepository(source, TestJson, StandardTestDispatcher(testScheduler))

        val first = repository.pack("nl")
        val readsAfterFirst = source.reads
        val second = repository.pack("nl")

        assertSame(first, second)
        assertEquals(readsAfterFirst, source.reads)
    }

    @Test
    fun `a language without a pack is an error, not an empty screen`() = runTest {
        val repository = ContentRepository(source, TestJson, StandardTestDispatcher(testScheduler))

        val failure = runCatching { repository.pack("ar") }.exceptionOrNull()

        assertEquals(MissingPackException::class, failure?.let { it::class })
    }

    @Test
    fun `a field the app does not know yet does not break reading`() {
        val text = """{"schemaVersion":1,"contentVersion":2,"language":"nl","addedLater":true,"themes":[]}"""

        assertEquals(2, TestJson.decodeFromString<Pack>(text).contentVersion)
    }

    @Test
    fun `a pack without its required fields is refused`() {
        assertThrows(Exception::class.java) { TestJson.decodeFromString<Pack>("""{"language":"nl"}""") }
    }
}
