package be.motrainer.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Enregistre une image de chaque écran dans `app/build/outputs/captures`, pour les relire à l'œil.
 * Ne vérifie rien et ne tourne qu'à la demande : `./gradlew testDebugUnitTest -Pcaptures`.
 * Le rendu vient d'un Android simulé (Robolectric) : fidèle pour la mise en page, pas pour un vrai téléphone.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-420dpi")
class ScreenCapturesTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun onlyOnDemand() {
        assumeTrue("Captures non demandées", System.getProperty("motrainer.captures") == "true")
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val folder = File("build/outputs/captures").apply { mkdirs() }
        File(folder, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun tap(tag: String) {
        waitFor(tag)
        compose.onNodeWithTag(tag).performClick()
    }

    private fun scrollAndTap(tag: String) {
        waitFor(tag)
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun chooseFrench() {
        scrollAndTap("language-fr")
        tap("language-confirm")
        waitFor("see-themes")
        waitForText("Bonjour")
    }

    /** Répond à la question affichée (toujours la réponse « a ») et passe à la suivante. */
    private fun answerAndContinue() {
        waitFor("quiz-validate")
        scrollAndTap("option-a")
        tap("quiz-validate")
        tap("quiz-next")
    }

    @Test
    fun `every screen of lot 1, in French`() {
        launch()
        waitFor("notice")
        capture("01-langue-nl")
        scrollAndTap("language-fr")
        capture("02-langue-fr")
        tap("language-confirm")
        waitFor("see-themes")
        waitForText("Bonjour")
        capture("03-accueil-premier-lancement")

        scrollAndTap("see-themes")
        waitFor("theme-VT")
        capture("04-themes")

        scrollAndTap("theme-WO")
        waitFor("lesson-title")
        capture("05-fiche")
        tap("lesson-quiz")

        waitFor("quiz-validate")
        capture("06-question")
        scrollAndTap("option-a")
        capture("07-question-reponse-choisie")
        tap("question-language-nl")
        capture("08-question-en-neerlandais")
        tap("question-language-fr")
        tap("quiz-validate")
        waitFor("quiz-next")
        capture("09-correction-1")
        tap("quiz-next")
        repeat(3) { round ->
            waitFor("quiz-validate")
            scrollAndTap("option-a")
            tap("quiz-validate")
            waitFor("quiz-next")
            capture("10-correction-${round + 2}")
            tap("quiz-next")
        }

        waitFor("quiz-validate")
        tap("quiz-close")
        waitFor("lesson-title")
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor("theme-VT")
        capture("11-themes-en-cours")
        tap("tab-home")
        waitFor("see-themes")
        capture("12-accueil-en-cours")

        // Un thème court jusqu'au bout, pour l'écran de résultat.
        tap("tab-themes")
        scrollAndTap("theme-VT")
        tap("lesson-quiz")
        repeat(21) { answerAndContinue() }
        waitFor("result-score")
        capture("13-resultat")
        compose.onNodeWithTag("result-review-title").performScrollTo()
        capture("14-resultat-a-revoir")
    }

    @Test
    @Config(qualifiers = "+night")
    fun `dark theme`() {
        launch()
        waitFor("notice")
        capture("20-sombre-langue")
        chooseFrench()
        capture("21-sombre-accueil")
        scrollAndTap("see-themes")
        scrollAndTap("theme-WO")
        waitFor("lesson-title")
        capture("22-sombre-fiche")
        tap("lesson-quiz")
        waitFor("quiz-validate")
        scrollAndTap("option-b")
        capture("23-sombre-question")
        tap("quiz-validate")
        waitFor("quiz-next")
        capture("24-sombre-correction")
    }

    @Test
    fun `text at 200 percent`() {
        RuntimeEnvironment.setFontScale(2f)
        launch()
        waitFor("notice")
        capture("30-grand-texte-langue")
        chooseFrench()
        capture("31-grand-texte-accueil")
        scrollAndTap("see-themes")
        waitFor("theme-VT")
        capture("32-grand-texte-themes")
        scrollAndTap("theme-WO")
        waitFor("lesson-title")
        capture("33-grand-texte-fiche")
        tap("lesson-quiz")
        waitFor("quiz-validate")
        scrollAndTap("option-b")
        capture("34-grand-texte-question")
        tap("quiz-validate")
        waitFor("quiz-next")
        capture("35-grand-texte-correction")
    }

    private companion object {
        const val TIMEOUT = 15_000L
    }
}
