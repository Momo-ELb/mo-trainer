package be.motrainer.app.spec

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import be.motrainer.app.R
import be.motrainer.app.settings.AppLanguage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Les « règles qui ne se discutent pas » de CLAUDE.md, vérifiées sur l'app telle qu'elle est construite. */
@RunWith(AndroidJUnit4::class)
class ProjectRulesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun resourcesIn(language: AppLanguage): Resources {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(language.tag))
        return context.createConfigurationContext(configuration).resources
    }

    /** Tous les textes de l'interface dans une langue, par nom de ressource. */
    private fun texts(language: AppLanguage): Map<String, String> {
        val resources = resourcesIn(language)
        return R.string::class.java.fields.associate { field -> field.name to resources.getString(field.getInt(null)) }
    }

    @Test
    fun `rule 1 - the app never presents itself as official`() {
        // Le mot n'apparaît que nié : « niet-officiële », « non officielle ».
        val word = Regex("offici", RegexOption.IGNORE_CASE)
        val negated = Regex("(niet-|non\\s)offici", RegexOption.IGNORE_CASE)

        for (language in AppLanguage.entries) for ((name, text) in texts(language)) {
            assertEquals(
                "${language.tag} $name : « $text »",
                negated.findAll(text).count(),
                word.findAll(text).count(),
            )
        }
    }

    @Test
    fun `rule 1 - the non-affiliation notice exists in every language`() {
        val dutch = texts(AppLanguage.Dutch)
        val french = texts(AppLanguage.French)

        assertTrue(dutch.getValue("notice_independent").contains("Onafhankelijke app"))
        assertTrue(dutch.getValue("notice_independent").contains("Vlaamse overheid"))
        assertTrue(dutch.getValue("notice_independent_short").contains("niet-officiële"))
        assertTrue(french.getValue("notice_independent").contains("App indépendante"))
        assertTrue(french.getValue("notice_independent").contains("gouvernement flamand"))
        assertTrue(french.getValue("notice_independent_short").contains("non officielle"))
    }

    @Test
    fun `rule 4 - the app cannot reach a server`() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions.orEmpty().toList()

        assertFalse(Manifest.permission.INTERNET in requested)
        // Seule permission tolérée : celle, interne à l'app, qu'AndroidX ajoute pour ses propres récepteurs.
        val foreign = requested.filterNot { it.startsWith(context.packageName) }
        assertTrue("Permissions demandées : $foreign", foreign.isEmpty())
    }

    @Test
    fun `every language of the app has its own interface texts`() {
        val dutch = texts(AppLanguage.Dutch)
        val french = texts(AppLanguage.French)

        assertEquals(dutch.keys, french.keys)
        for (name in listOf("language_title", "action_continue", "quiz_validate", "quiz_next", "result_retry", "notice_independent")) {
            assertNotEquals("$name n'est pas traduit", dutch.getValue(name), french.getValue(name))
        }
        assertEquals("Doorgaan", dutch.getValue("action_continue"))
        assertEquals("Continuer", french.getValue("action_continue"))
    }

    @Test
    fun `no interface text is left empty`() {
        for (language in AppLanguage.entries) for ((name, text) in texts(language)) {
            assertTrue("${language.tag} $name est vide", text.isNotBlank())
        }
    }
}
