package be.motrainer.app.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.LayoutDirection
import be.motrainer.app.settings.AppLanguage
import java.util.Locale

/**
 * Affiche [content] dans la langue choisie dans l'app, quelle que soit la langue du téléphone :
 * textes (`stringResource`), pluriels et sens de lecture (droite à gauche pour l'arabe).
 *
 * Tant qu'aucune langue n'est choisie ([language] vaut `null`), la langue du téléphone s'applique.
 */
@Composable
fun ProvideAppLanguage(language: AppLanguage?, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val localized = remember(base, language) {
        if (language == null) base else LocalizedContext(base, Locale.forLanguageTag(language.tag))
    }
    val configuration = localized.resources.configuration
    val direction =
        if (configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalResources provides localized.resources,
        LocalLayoutDirection provides direction,
        content = content,
    )
}

/**
 * Le contexte de l'activité avec les ressources d'une autre langue.
 * Il reste un [ContextWrapper] de l'activité : Hilt et la navigation la retrouvent par `baseContext`.
 */
private class LocalizedContext(base: Context, locale: Locale) : ContextWrapper(base) {
    private val localized: Context = base.createConfigurationContext(
        Configuration(base.resources.configuration).apply { setLocale(locale) },
    )

    override fun getResources(): Resources = localized.resources

    override fun getAssets(): AssetManager = localized.assets
}
