package be.motrainer.app.ui.lesson

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import be.motrainer.app.R
import be.motrainer.app.content.ContentRepository
import be.motrainer.app.content.LessonPoint
import be.motrainer.app.content.PackLesson
import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.study.StudyRepository
import be.motrainer.app.study.ThemeStatus
import be.motrainer.app.ui.Routes
import be.motrainer.app.ui.components.ErrorBox
import be.motrainer.app.ui.components.IconAction
import be.motrainer.app.ui.components.LoadingBox
import be.motrainer.app.ui.components.PrimaryButton
import be.motrainer.app.ui.components.QuietButton
import be.motrainer.app.ui.components.ScreenTitle
import be.motrainer.app.ui.components.SourceLinks
import be.motrainer.app.ui.formatDate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface LessonUiState {
    data object Loading : LessonUiState
    data object Error : LessonUiState
    data class Ready(
        val themeId: String,
        val themeTitle: String,
        val lessons: List<PackLesson>,
        /** Dans une autre langue que le néerlandais, le mot néerlandais à retenir est marqué « NL ». */
        val markDutchTerms: Boolean,
        val status: ThemeStatus,
    ) : LessonUiState
}

@HiltViewModel
class LessonViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    study: StudyRepository,
    content: ContentRepository,
) : ViewModel() {
    private val themeId: String = checkNotNull(savedStateHandle[Routes.THEME_ID])

    val state: StateFlow<LessonUiState> = study.overview()
        .map { overview ->
            val language = study.currentLanguage()
            val theme = content.theme(language.tag, themeId)
            val progress = overview.themes.firstOrNull { it.themeId == themeId }
            if (theme == null || progress == null) {
                LessonUiState.Error
            } else {
                LessonUiState.Ready(
                    themeId = themeId,
                    themeTitle = theme.title,
                    lessons = theme.lessons,
                    markDutchTerms = language != AppLanguage.Dutch,
                    status = progress.status,
                )
            }
        }
        .catch { emit(LessonUiState.Error) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LessonUiState.Loading)
}

/** Les fiches d'un thème, l'une après l'autre, puis le quiz. */
@Composable
fun LessonScreen(
    onBack: () -> Unit,
    onQuiz: (String) -> Unit,
    onResult: (String) -> Unit,
    viewModel: LessonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var index by rememberSaveable { mutableIntStateOf(0) }
    // Retour revient à la fiche d'avant, puis à la liste des thèmes.
    val goBack: () -> Unit = { if (index > 0) index-- else onBack() }
    BackHandler(enabled = index > 0) { index-- }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        when (val current = state) {
            LessonUiState.Loading -> LoadingBox()
            LessonUiState.Error -> ErrorBox()
            is LessonUiState.Ready -> {
                val openQuiz = {
                    if (current.status == ThemeStatus.Done) onResult(current.themeId) else onQuiz(current.themeId)
                }
                val quizLabel = stringResource(
                    when (current.status) {
                        ThemeStatus.NotStarted -> R.string.lesson_start_quiz
                        ThemeStatus.InProgress -> R.string.lesson_resume_quiz
                        ThemeStatus.Done -> R.string.action_see_result
                    },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconAction(R.drawable.ic_back, stringResource(R.string.action_back), goBack)
                    Text(
                        stringResource(R.string.lesson_theme, current.themeTitle),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val lesson = current.lessons.getOrNull(index.coerceIn(0, (current.lessons.size - 1).coerceAtLeast(0)))
                val isLast = index >= current.lessons.size - 1
                val scroll = rememberScrollState()
                LaunchedEffect(index) { scroll.scrollTo(0) }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(scroll)
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (lesson != null) {
                        LessonBody(lesson, index + 1, current.lessons.size, current.markDutchTerms)
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (isLast) {
                    PrimaryButton(quizLabel, openQuiz, Modifier.testTag("lesson-quiz"))
                } else {
                    PrimaryButton(stringResource(R.string.lesson_next), { index++ }, Modifier.testTag("lesson-next"))
                    QuietButton(stringResource(R.string.lesson_to_quiz), openQuiz, Modifier.testTag("lesson-quiz"))
                }
            }
        }
    }
}

@Composable
private fun LessonBody(lesson: PackLesson, position: Int, count: Int, markDutchTerms: Boolean) {
    Text(
        stringResource(R.string.lesson_position, position, count),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ScreenTitle(lesson.title, Modifier.testTag("lesson-title"), style = MaterialTheme.typography.headlineSmall)
    lesson.points.forEachIndexed { number, point ->
        PointCard(number + 1, point, markDutchTerms)
    }
    SourceLinks(lesson.sources)
    Text(
        stringResource(R.string.verified_on, formatDate(lesson.verifiedOn)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PointCard(number: Int, point: LessonPoint, markDutchTerms: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant, shape)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .defaultMinSize(minWidth = 28.dp, minHeight = 28.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(number.toString(), style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(point.text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            val term = point.term
            if (term != null) {
                val gloss = point.termGloss
                Text(
                    text = when {
                        !markDutchTerms -> term
                        gloss != null -> stringResource(R.string.lesson_term_gloss, term, gloss)
                        else -> stringResource(R.string.lesson_term, term)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
    }
}
