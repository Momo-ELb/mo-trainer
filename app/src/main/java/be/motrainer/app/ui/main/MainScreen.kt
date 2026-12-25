package be.motrainer.app.ui.main

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import be.motrainer.app.R
import be.motrainer.app.study.StudyOverview
import be.motrainer.app.study.StudyRepository
import be.motrainer.app.study.ThemeProgress
import be.motrainer.app.study.ThemeStatus
import be.motrainer.app.ui.components.ErrorBox
import be.motrainer.app.ui.components.IconAction
import be.motrainer.app.ui.components.IndependenceNotice
import be.motrainer.app.ui.components.LoadingBox
import be.motrainer.app.ui.components.PrimaryButton
import be.motrainer.app.ui.components.ProgressBar
import be.motrainer.app.ui.components.ProgressRing
import be.motrainer.app.ui.components.ScreenTitle
import be.motrainer.app.ui.theme.LocalExtraColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface MainUiState {
    data object Loading : MainUiState
    data object Error : MainUiState
    data class Ready(val overview: StudyOverview) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(study: StudyRepository) : ViewModel() {
    val state: StateFlow<MainUiState> = study.overview()
        .map<StudyOverview, MainUiState> { MainUiState.Ready(it) }
        .catch { emit(MainUiState.Error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MainUiState.Loading)
}

private enum class MainTab { Home, Themes }

@DrawableRes
fun themeIcon(themeId: String): Int = when (themeId) {
    "SL" -> R.drawable.ic_theme_sl
    "VS" -> R.drawable.ic_theme_vs
    "GE" -> R.drawable.ic_theme_ge
    "WE" -> R.drawable.ic_theme_we
    "WO" -> R.drawable.ic_theme_wo
    "GH" -> R.drawable.ic_theme_gh
    "ON" -> R.drawable.ic_theme_on
    "PD" -> R.drawable.ic_theme_pd
    "MO" -> R.drawable.ic_theme_mo
    "CO" -> R.drawable.ic_theme_co
    "VT" -> R.drawable.ic_theme_vt
    else -> R.drawable.ic_themes
}

/** Accueil et liste des thèmes, avec la barre du bas. L'onglet Progression arrive au lot 2. */
@Composable
fun MainScreen(
    onOpenTheme: (String) -> Unit,
    onResumeQuiz: (String) -> Unit,
    onChangeLanguage: () -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    BackHandler(enabled = tab != MainTab.Home) { tab = MainTab.Home }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.weight(1f).statusBarsPadding()) {
            when (val current = state) {
                MainUiState.Loading -> LoadingBox()
                MainUiState.Error -> ErrorBox()
                is MainUiState.Ready -> when (tab) {
                    MainTab.Home -> HomeContent(
                        overview = current.overview,
                        onOpenTheme = onOpenTheme,
                        onResumeQuiz = onResumeQuiz,
                        onSeeThemes = { tab = MainTab.Themes },
                        onChangeLanguage = onChangeLanguage,
                    )
                    MainTab.Themes -> ThemesContent(current.overview.themes, onOpenTheme)
                }
            }
        }
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            NavigationBarItem(
                selected = tab == MainTab.Home,
                onClick = { tab = MainTab.Home },
                icon = { Icon(painterResource(R.drawable.ic_home), contentDescription = null) },
                label = { Text(stringResource(R.string.nav_home), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("tab-home"),
            )
            NavigationBarItem(
                selected = tab == MainTab.Themes,
                onClick = { tab = MainTab.Themes },
                icon = { Icon(painterResource(R.drawable.ic_themes), contentDescription = null) },
                label = { Text(stringResource(R.string.nav_themes), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("tab-themes"),
            )
        }
    }
}

@Composable
private fun HomeContent(
    overview: StudyOverview,
    onOpenTheme: (String) -> Unit,
    onResumeQuiz: (String) -> Unit,
    onSeeThemes: () -> Unit,
    onChangeLanguage: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScreenTitle(stringResource(R.string.home_greeting), Modifier.weight(1f))
            IconAction(
                icon = R.drawable.ic_settings,
                description = stringResource(R.string.home_change_language),
                onClick = onChangeLanguage,
                modifier = Modifier.testTag("change-language"),
            )
        }
        PreparationCard(overview)
        overview.suggested?.let { theme ->
            SuggestedThemeCard(
                theme = theme,
                onClick = {
                    if (theme.status == ThemeStatus.InProgress) onResumeQuiz(theme.themeId) else onOpenTheme(theme.themeId)
                },
            )
        }
        SimulationCard()
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onSeeThemes)
                .testTag("see-themes")
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.home_see_themes, overview.themes.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Icon(
                painterResource(R.drawable.ic_chevron),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        IndependenceNotice(stringResource(R.string.notice_independent_short))
    }
}

/** L'avancement global. Le verdict « prêt / pas encore prêt » dépend des simulations : lot 2. */
@Composable
private fun PreparationCard(overview: StudyOverview) {
    val extra = LocalExtraColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(extra.heroCard)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ProgressRing(
            fraction = overview.percentAnswered / 100f,
            label = stringResource(R.string.result_percent, overview.percentAnswered),
            description = stringResource(R.string.home_progress_description, overview.percentAnswered),
            diameter = 84.dp,
            stroke = 8.dp,
            trackColor = extra.heroTrack,
            color = extra.accent,
            labelColor = extra.onHeroCard,
            labelStyle = MaterialTheme.typography.titleMedium,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.home_preparation),
                style = MaterialTheme.typography.titleLarge,
                color = extra.onHeroCard,
            )
            Text(
                stringResource(R.string.home_themes_started, overview.themesStarted, overview.themes.size),
                style = MaterialTheme.typography.bodySmall,
                color = extra.onHeroCardMuted,
            )
            Text(
                stringResource(R.string.home_questions_done, overview.questionsAnswered, overview.questionsTotal),
                style = MaterialTheme.typography.bodySmall,
                color = extra.onHeroCardMuted,
            )
        }
    }
}

@Composable
private fun SuggestedThemeCard(theme: ThemeProgress, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ThemeIcon(theme.themeId, background = colors.primaryContainer, tint = colors.onPrimaryContainer, size = 44)
            Column {
                Text(
                    stringResource(
                        when (theme.status) {
                            ThemeStatus.InProgress -> R.string.home_resume
                            ThemeStatus.NotStarted -> R.string.theme_not_started
                            ThemeStatus.Done -> R.string.theme_done
                        },
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Text(theme.title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            }
        }
        val progress = pluralStringResource(R.plurals.questions_progress, theme.answered, theme.answered, theme.total)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ProgressBar(
                fraction = if (theme.total == 0) 0f else theme.answered.toFloat() / theme.total,
                description = progress,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(progress, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        PrimaryButton(
            text = stringResource(
                when (theme.status) {
                    ThemeStatus.InProgress -> R.string.action_continue
                    ThemeStatus.NotStarted -> R.string.home_start
                    ThemeStatus.Done -> R.string.home_review
                },
            ),
            onClick = onClick,
            modifier = Modifier.testTag("suggested-theme"),
        )
    }
}

/** La simulation d'examen arrive au lot 2 : la carte l'annonce sans être cliquable. */
@Composable
private fun SimulationCard() {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.tertiaryContainer)
            .border(1.dp, LocalExtraColors.current.amberBorder, shape)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.home_simulation_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onTertiaryContainer,
            )
            Text(
                stringResource(R.string.home_simulation_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onTertiaryContainer,
            )
        }
        Text(
            stringResource(R.string.home_soon),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onTertiaryContainer,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, LocalExtraColors.current.amberBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ThemesContent(themes: List<ThemeProgress>, onOpenTheme: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(stringResource(R.string.nav_themes))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (theme in themes) {
                ThemeRow(theme, onClick = { onOpenTheme(theme.themeId) })
            }
        }
    }
}

@Composable
private fun ThemeRow(theme: ThemeProgress, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("theme-${theme.themeId}")
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (theme.status) {
            ThemeStatus.NotStarted ->
                ThemeIcon(theme.themeId, background = colors.surfaceVariant, tint = colors.onSurface, size = 36)
            ThemeStatus.InProgress ->
                ThemeIcon(theme.themeId, background = colors.primaryContainer, tint = colors.onPrimaryContainer, size = 36)
            ThemeStatus.Done ->
                IconTile(R.drawable.ic_check, background = colors.primary, tint = colors.onPrimary, size = 36)
        }
        val status = when (theme.status) {
            ThemeStatus.NotStarted -> stringResource(R.string.theme_not_started)
            ThemeStatus.InProgress -> stringResource(R.string.theme_in_progress, theme.answered, theme.total)
            ThemeStatus.Done -> stringResource(R.string.theme_done)
        }
        val statusStyle =
            if (theme.status == ThemeStatus.Done) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall
        val statusColor = if (theme.status == ThemeStatus.Done) colors.primary else colors.onSurfaceVariant
        val statusModifier = Modifier.testTag("theme-status-${theme.themeId}")
        if (LocalDensity.current.fontScale >= LARGE_TEXT) {
            // Texte agrandi : l'état passe sous le nom, pour ne pas couper les mots.
            Column(Modifier.weight(1f)) {
                Text(theme.title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(status, style = statusStyle, color = statusColor, modifier = statusModifier)
            }
        } else {
            Text(
                theme.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(status, style = statusStyle, color = statusColor, modifier = statusModifier)
        }
    }
}

/** À partir de cette taille de police du système, les lignes passent en deux étages. */
private const val LARGE_TEXT = 1.3f

@Composable
private fun ThemeIcon(themeId: String, background: Color, tint: Color, size: Int) {
    IconTile(themeIcon(themeId), background, tint, size)
}

@Composable
private fun IconTile(@DrawableRes icon: Int, background: Color, tint: Color, size: Int) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 3.6f).dp))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}
