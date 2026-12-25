package be.motrainer.app.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import be.motrainer.app.R
import be.motrainer.app.content.ContentRepository
import be.motrainer.app.progress.ProgressRepository
import be.motrainer.app.quiz.QuizEngine
import be.motrainer.app.quiz.ThemeScore
import be.motrainer.app.study.StudyRepository
import be.motrainer.app.ui.Routes
import be.motrainer.app.ui.components.Badge
import be.motrainer.app.ui.components.ErrorBox
import be.motrainer.app.ui.components.LoadingBox
import be.motrainer.app.ui.components.PrimaryButton
import be.motrainer.app.ui.components.ProgressRing
import be.motrainer.app.ui.components.QuietButton
import be.motrainer.app.ui.components.ScreenTitle
import be.motrainer.app.ui.theme.LocalExtraColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Une question ratée, avec la réponse qu'il fallait donner. */
data class ReviewItem(val questionId: String, val prompt: String, val rightAnswer: String)

sealed interface ResultUiState {
    data object Loading : ResultUiState
    data object Error : ResultUiState
    data class Ready(
        val themeId: String,
        val themeTitle: String,
        val score: ThemeScore,
        val toReview: List<ReviewItem>,
    ) : ResultUiState {
        /** Le test MO demande 70 % au total : on félicite à partir de ce seuil. */
        val isGood: Boolean get() = score.percent >= PASS_PERCENT
    }

    companion object {
        const val PASS_PERCENT = 70
    }
}

@HiltViewModel
class ResultViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val study: StudyRepository,
    private val content: ContentRepository,
    private val progress: ProgressRepository,
) : ViewModel() {
    private val themeId: String = checkNotNull(savedStateHandle[Routes.THEME_ID])

    private val _state = MutableStateFlow<ResultUiState>(ResultUiState.Loading)
    val state: StateFlow<ResultUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { _state.value = load() }
    }

    private suspend fun load(): ResultUiState = try {
        val theme = content.theme(study.currentLanguage().tag, themeId)
        if (theme == null) {
            ResultUiState.Error
        } else {
            val chosen = progress.answersOf(themeId).associate { it.questionId to it.chosenOptionId }
            val score = QuizEngine.score(theme.questions, chosen)
            val byId = theme.questions.associateBy { it.id }
            ResultUiState.Ready(
                themeId = themeId,
                themeTitle = theme.title,
                score = score,
                toReview = score.wrongQuestionIds.mapNotNull { id ->
                    val question = byId[id] ?: return@mapNotNull null
                    val answer = question.options.firstOrNull { it.id == question.answer } ?: return@mapNotNull null
                    ReviewItem(id, question.prompt, answer.text)
                },
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        ResultUiState.Error
    }

    /** Efface les réponses du thème, puis appelle [onReady] pour relancer le quiz. */
    fun retry(onReady: () -> Unit) {
        viewModelScope.launch {
            progress.restart(themeId)
            onReady()
        }
    }
}

@Composable
fun ResultScreen(
    onContinue: () -> Unit,
    onRetry: (String) -> Unit,
    viewModel: ResultViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        when (val current = state) {
            ResultUiState.Loading -> LoadingBox()
            ResultUiState.Error -> ErrorBox()
            is ResultUiState.Ready -> {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ResultSummary(current)
                    ReviewList(current.toReview)
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton(stringResource(R.string.action_continue), onContinue, Modifier.testTag("result-continue"))
                QuietButton(
                    text = stringResource(R.string.result_retry),
                    onClick = { viewModel.retry { onRetry(current.themeId) } },
                    modifier = Modifier.testTag("result-retry"),
                )
            }
        }
    }
}

@Composable
private fun ResultSummary(state: ResultUiState.Ready) {
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.result_header, state.themeTitle),
        style = MaterialTheme.typography.titleSmall,
        color = colors.onSurfaceVariant,
    )
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProgressRing(
            fraction = state.score.percent / 100f,
            label = stringResource(R.string.result_percent, state.score.percent),
            description = stringResource(R.string.result_percent_description, state.score.percent),
            diameter = 148.dp,
            stroke = 12.dp,
            trackColor = LocalExtraColors.current.track,
            color = colors.primary,
            labelColor = colors.onBackground,
            labelStyle = MaterialTheme.typography.displaySmall,
        )
        ScreenTitle(
            stringResource(if (state.isGood) R.string.result_title_good else R.string.result_title_keep),
            Modifier.testTag("result-title"),
        )
        Text(
            pluralStringResource(R.plurals.result_score, state.score.correct, state.score.correct, state.score.total),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("result-score"),
        )
    }
}

@Composable
private fun ReviewList(items: List<ReviewItem>) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = if (items.isEmpty()) {
            stringResource(R.string.result_all_right)
        } else {
            pluralStringResource(R.plurals.result_to_review, items.size, items.size)
        },
        style = MaterialTheme.typography.labelMedium,
        color = colors.onSurfaceVariant,
        modifier = Modifier
            .testTag("result-review-title")
            .semantics { heading() },
    )
    for (item in items) {
        val shape = RoundedCornerShape(16.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant, shape)
                .testTag("review-${item.questionId}")
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Badge(R.drawable.ic_close, background = colors.error, tint = colors.onError, size = 20.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.prompt, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                Text(
                    stringResource(R.string.result_right_answer, item.rightAnswer),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}
