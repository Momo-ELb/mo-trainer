package be.motrainer.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Les langues de l'interface. Chacune doit avoir ses textes (`res/values-xx`) et son pack de contenu. */
enum class AppLanguage(val tag: String, val displayName: String) {
    French("fr", "Français"),
    Dutch("nl", "Nederlands"),
    ;

    companion object {
        /** Le test MO se passe en Flandre : sans autre indication, l'app démarre en néerlandais. */
        val Default = Dutch

        fun fromTag(tag: String?): AppLanguage? = entries.firstOrNull { it.tag == tag }
    }
}

@Singleton
class SettingsRepository @Inject constructor(
    private val store: DataStore<Preferences>,
) {
    /** `null` tant que la personne n'a pas choisi sa langue. */
    val language: Flow<AppLanguage?> =
        store.data.map { AppLanguage.fromTag(it[LANGUAGE]) }.distinctUntilChanged()

    suspend fun setLanguage(language: AppLanguage) {
        store.edit { it[LANGUAGE] = language.tag }
    }

    private companion object {
        val LANGUAGE = stringPreferencesKey("language")
    }
}
