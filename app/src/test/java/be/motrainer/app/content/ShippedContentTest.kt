package be.motrainer.app.content

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import be.motrainer.app.TestJson
import be.motrainer.app.settings.AppLanguage
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Lit les vrais packs embarqués dans l'APK, avec le code de l'app. */
@RunWith(AndroidJUnit4::class)
class ShippedContentTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repository = ContentRepository(AssetPackSource(context.assets), TestJson, Dispatchers.Unconfined)

    private fun packs(): List<Pack> = runBlocking { repository.languages().map { repository.pack(it) } }

    @Test
    fun `every language of the app has its pack`() = runBlocking {
        val shipped = repository.languages()

        for (language in AppLanguage.entries) {
            assertTrue("Pas de pack pour ${language.tag}", language.tag in shipped)
            assertEquals(language.tag, repository.pack(language.tag).language)
        }
    }

    @Test
    fun `each pack is the file announced by the manifest`() = runBlocking {
        for (entry in repository.manifest().packs) {
            val bytes = context.assets.open("content/${entry.file}").use { it.readBytes() }
            val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

            assertEquals("Taille de ${entry.file}", entry.bytes, bytes.size.toLong())
            assertEquals("Empreinte de ${entry.file}", entry.sha256, sha256)
        }
    }

    @Test
    fun `each pack holds the eleven themes of the course`() {
        val expected = listOf("SL", "VS", "GE", "WE", "WO", "GH", "ON", "PD", "MO", "CO", "VT")

        for (pack in packs()) {
            assertEquals(pack.language, expected, pack.themes.sortedBy { it.order }.map { it.id })
        }
    }

    @Test
    fun `every theme can be studied, with lessons and at least twenty questions`() {
        for (pack in packs()) for (theme in pack.themes) {
            assertTrue("${pack.language} ${theme.id} : pas de fiche", theme.lessons.isNotEmpty())
            assertTrue("${pack.language} ${theme.id} : ${theme.questions.size} questions", theme.questions.size >= 20)
            assertTrue("${pack.language} ${theme.id} : fiche sans point", theme.lessons.all { it.points.isNotEmpty() })
        }
    }

    @Test
    fun `every question can be asked and corrected`() {
        for (pack in packs()) for (theme in pack.themes) for (question in theme.questions) {
            val label = "${pack.language} ${question.id}"
            val ids = question.options.map { it.id }

            assertTrue("$label : moins de trois réponses", ids.size >= 3)
            assertEquals("$label : réponses en double", ids.size, ids.toSet().size)
            assertTrue("$label : la bonne réponse n'est pas proposée", question.answer in ids)
            assertTrue("$label : énoncé vide", question.prompt.isNotBlank())
            assertTrue("$label : réponse vide", question.options.all { it.text.isNotBlank() })
            assertTrue("$label : pas d'explication", question.explanation.isNotBlank())
            assertTrue("$label : pas de source", question.sources.isNotEmpty())
            assertTrue("$label : source sans adresse https", question.sources.all { it.url.startsWith("https://") })
        }
    }

    @Test
    fun `a question has a single wording in each theme`() {
        // Le test de bout en bout et la relecture retrouvent une question par son énoncé.
        for (pack in packs()) for (theme in pack.themes) {
            val prompts = theme.questions.map { it.prompt }
            assertEquals("${pack.language} ${theme.id}", prompts.size, prompts.toSet().size)
        }
    }

    @Test
    fun `all languages ask the same questions with the same right answers`() {
        // La progression est enregistrée par identifiant : elle doit rester juste quand on change de langue.
        fun shape(pack: Pack) = pack.themes.sortedBy { it.order }.map { theme ->
            theme.id to theme.questions.map { question -> Triple(question.id, question.answer, question.options.map { it.id }) }
        }
        val all = packs()
        val reference = shape(all.first())

        for (pack in all.drop(1)) {
            assertEquals("${pack.language} diffère de ${all.first().language}", reference, shape(pack))
        }
    }

    @Test
    fun `the sixty values questions are on board`() {
        for (pack in packs()) {
            val values = pack.themes.sumOf { theme -> theme.questions.count { it.isValues } }
            assertTrue("${pack.language} : $values questions de valeurs", values >= 60)
        }
    }
}
