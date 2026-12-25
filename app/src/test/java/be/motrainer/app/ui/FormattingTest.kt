package be.motrainer.app.ui

import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.ui.language.suggestedLanguage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattingTest {
    @Test
    fun `a source is shown by the name of its site`() {
        assertEquals("vlaanderen.be", sourceHost("https://www.vlaanderen.be/bouwen-wonen-en-energie/huren"))
        assertEquals("health.belgium.be", sourceHost("https://www.health.belgium.be/nl/euthanasie"))
        assertEquals("dekamer.be", sourceHost("https://www.dekamer.be/kvvcr/pdf_sections/grondwet.pdf"))
    }

    @Test
    fun `an address that cannot be read is shown as it is`() {
        assertEquals("pas une adresse", sourceHost("pas une adresse"))
        assertEquals("", sourceHost(""))
    }

    @Test
    fun `dates are written the Belgian way`() {
        assertEquals("24/12/2026", formatDate("2026-12-24"))
        assertEquals("01/02/2027", formatDate("2027-02-01"))
    }

    @Test
    fun `a date in another form is left untouched`() {
        assertEquals("24 décembre", formatDate("24 décembre"))
        assertEquals("2026-12", formatDate("2026-12"))
        assertEquals("", formatDate(""))
    }

    @Test
    fun `the phone language is proposed first when the app has it`() {
        assertEquals(AppLanguage.French, suggestedLanguage(Locale.forLanguageTag("fr-BE")))
        assertEquals(AppLanguage.Dutch, suggestedLanguage(Locale.forLanguageTag("nl-BE")))
    }

    @Test
    fun `Dutch is proposed when the app does not have the phone language`() {
        assertEquals(AppLanguage.Dutch, suggestedLanguage(Locale.forLanguageTag("tr-TR")))
        assertEquals(AppLanguage.Dutch, suggestedLanguage(Locale.ENGLISH))
    }
}
