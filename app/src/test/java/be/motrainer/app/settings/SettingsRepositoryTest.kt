package be.motrainer.app.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import be.motrainer.app.InMemoryPreferences
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `no language is chosen on a first launch`() = runBlocking {
        assertNull(SettingsRepository(InMemoryPreferences()).language.first())
    }

    @Test
    fun `the chosen language is the one read back`() = runBlocking {
        val settings = SettingsRepository(InMemoryPreferences())

        settings.setLanguage(AppLanguage.French)
        assertEquals(AppLanguage.French, settings.language.first())

        settings.setLanguage(AppLanguage.Dutch)
        assertEquals(AppLanguage.Dutch, settings.language.first())
    }

    @Test
    fun `the language survives closing the app`() = runBlocking {
        // Un vrai fichier DataStore, ouvert deux fois de suite comme entre deux lancements.
        val file = File(folder.root, "settings.preferences_pb")

        val firstLaunch = Job()
        val firstStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + firstLaunch)) { file }
        SettingsRepository(firstStore).setLanguage(AppLanguage.French)
        firstLaunch.cancelAndJoin()

        val secondLaunch = Job()
        val secondStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + secondLaunch)) { file }
        assertEquals(AppLanguage.French, SettingsRepository(secondStore).language.first())
        secondLaunch.cancelAndJoin()
    }

    @Test
    fun `an unknown saved language is treated as not chosen`() {
        assertNull(AppLanguage.fromTag("xx"))
        assertNull(AppLanguage.fromTag(null))
        assertEquals(AppLanguage.French, AppLanguage.fromTag("fr"))
    }

    @Test
    fun `the app starts in Dutch, the language of the test`() {
        assertEquals(AppLanguage.Dutch, AppLanguage.Default)
    }
}
