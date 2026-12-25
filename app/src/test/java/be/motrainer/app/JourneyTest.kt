package be.motrainer.app

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import be.motrainer.app.content.Pack
import be.motrainer.app.content.PackQuestion
import be.motrainer.app.content.PackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * De bout en bout : la vraie activité, la vraie injection Hilt, la vraie base Room,
 * le vrai fichier de réglages et les vrais packs de contenu. Les tests touchent l'écran
 * comme une personne le ferait, dans un Android simulé sur la JVM (Robolectric).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JourneyTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun shippedTheme(language: String, themeId: String): PackTheme {
        val text = context.assets.open("content/$language.json").bufferedReader().use { it.readText() }
        return TestJson.decodeFromString<Pack>(text).themes.first { it.id == themeId }
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Touche un élément fixe de l'écran (bouton du bas, barre du haut). */
    private fun tap(tag: String) {
        waitFor(tag)
        compose.onNodeWithTag(tag).performClick()
    }

    /** Touche un élément d'une liste qui défile, après l'avoir amené à l'écran. */
    private fun scrollAndTap(tag: String) {
        waitFor(tag)
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun textOf(tag: String): String? =
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()
            ?.config?.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }

    /** Attend que l'élément affiche [expected] : l'écran se met à jour un instant après l'action. */
    private fun assertShows(tag: String, expected: String) {
        runCatching { compose.waitUntil(TIMEOUT) { textOf(tag) == expected } }
        assertEquals(tag, expected, textOf(tag))
    }

    private fun assertOnScreen(text: String) {
        runCatching { compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() } }
        compose.onNodeWithText(text).assertIsDisplayed()
    }

    private fun chooseFrench() {
        scrollAndTap("language-fr")
        tap("language-confirm")
        waitFor("see-themes")
        assertOnScreen("Bonjour")
    }

    /** La question à l'écran, retrouvée par son énoncé. */
    private fun questionOnScreen(theme: PackTheme): PackQuestion {
        waitFor("quiz-validate")
        waitFor("question-prompt")
        val prompt = textOf("question-prompt")
        return theme.questions.single { it.prompt == prompt }
    }

    private fun answer(optionId: String) {
        scrollAndTap("option-$optionId")
        tap("quiz-validate")
        waitFor("quiz-next")
    }

    @Test
    fun `the first screen shows the non-affiliation notice and the languages`() {
        waitFor("notice")

        // Règle du projet : la mention est visible dès le premier écran.
        compose.onNodeWithTag("notice").assertIsDisplayed()
        assertTrue(textOf("notice").orEmpty().startsWith("Onafhankelijke app"))
        compose.onNodeWithTag("language-nl").assertIsSelected()
        compose.onNodeWithTag("language-fr").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("language-confirm").assertIsEnabled()
    }

    @Test
    fun `touching a language switches the screen to that language at once`() {
        scrollAndTap("language-fr")

        compose.onNodeWithTag("language-fr").assertIsSelected()
        assertOnScreen("Choisissez votre langue")
        assertTrue(textOf("notice").orEmpty().startsWith("App indépendante"))
    }

    @Test
    fun `the chosen language is still there after the screen is rebuilt`() {
        chooseFrench()

        compose.activityRule.scenario.recreate()

        waitFor("see-themes")
        assertOnScreen("Bonjour")
    }

    @Test
    fun `the language can be changed later from the home screen`() {
        chooseFrench()

        tap("change-language")
        scrollAndTap("language-nl")
        tap("language-confirm")

        waitFor("see-themes")
        assertOnScreen("Hallo")
    }

    @Test
    fun `a whole theme - lessons, quiz, corrections, result, then a new start`() {
        val theme = shippedTheme("fr", THEME)
        val dutch = shippedTheme("nl", THEME)
        val total = theme.questions.size

        chooseFrench()
        scrollAndTap("see-themes")
        assertShows("theme-status-$THEME", "À commencer")
        scrollAndTap("theme-$THEME")

        // Les fiches, l'une après l'autre.
        assertShows("lesson-title", theme.lessons[0].title)
        tap("lesson-next")
        assertShows("lesson-title", theme.lessons[1].title)
        tap("lesson-quiz")

        // Première question : on la lit aussi en néerlandais, puis on se trompe.
        val first = questionOnScreen(theme)
        assertShows("quiz-position", "1 / $total")
        compose.onNodeWithTag("quiz-validate").assertIsNotEnabled()
        tap("question-language-nl")
        assertShows("question-prompt", dutch.questions.first { it.id == first.id }.prompt)
        tap("question-language-fr")
        assertShows("question-prompt", first.prompt)
        answer(first.options.first { it.id != first.answer }.id)
        waitFor("banner-wrong")
        assertShows("explanation", first.explanation)
        tap("quiz-next")

        // Deuxième question : bonne réponse.
        val second = questionOnScreen(theme)
        assertShows("quiz-position", "2 / $total")
        answer(second.answer)
        waitFor("banner-right")
        tap("quiz-next")

        // On quitte le quiz, puis on reprend : il repart à la troisième question.
        waitFor("quiz-validate")
        tap("quiz-close")
        tap("lesson-quiz")
        val seen = mutableSetOf(first.id, second.id)
        for (position in 3..total) {
            val question = questionOnScreen(theme)
            assertShows("quiz-position", "$position / $total")
            assertTrue("${question.id} est posée deux fois", seen.add(question.id))
            answer(question.answer)
            tap("quiz-next")
        }

        // Le résultat : une seule erreur, celle de la première question.
        assertShows("result-score", "${total - 1} bonnes réponses sur $total")
        assertShows("result-review-title", "1 question à revoir")
        compose.onNodeWithTag("review-${first.id}").performScrollTo().assertIsDisplayed()
        tap("result-continue")
        assertShows("theme-status-$THEME", "Terminé")

        // Refaire le quiz efface les réponses du thème.
        scrollAndTap("theme-$THEME")
        tap("lesson-next")
        tap("lesson-next")
        tap("lesson-quiz")
        tap("result-retry")
        waitFor("quiz-validate")
        assertShows("quiz-position", "1 / $total")
    }

    private companion object {
        /** « Vrije tijd », le thème le plus court. */
        const val THEME = "VT"
        const val TIMEOUT = 15_000L
    }
}
