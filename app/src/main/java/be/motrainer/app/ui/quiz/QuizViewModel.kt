package be.motrainer.app.ui.quiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import be.motrainer.app.content.ContentRepository
import be.motrainer.app.content.PackQuestion
import be.motrainer.app.content.SourceRef
import be.motrainer.app.progress.ProgressRepository
import be.motrainer.app.quiz.QuizEngine
import be.motrainer.app.quiz.QuizItem
import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.study.StudyRepository
import be.motrainer.app.ui.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class OptionUi(val id: String, val letter: String, val text: String)

data class CorrectionUi(
    val correct: Boolean,
    val answerId: String,
    val answerLetter: String,
    val explanation: String,
    val sources: List<SourceRef>,
    /** Questions qui restent dans le thème après celle-ci. */
    val remaining: Int,
)

sealed interface QuizUiState {
    data object Loading : QuizUiState
    data object Error : QuizUiState

    /** Toutes les questions du thème ont une réponse : place au résultat. */
    data class Finished(val themeId: String) : QuizUiState

    data class Question(
        val themeId: String,
        val themeTitle: String,
        val questionId: String,
        /** Rang de la question dans le thème, à partir de 1, et nombre de questions du thème. */
        val position: Int,
        val total: Int,
        /** Langues entre lesquelles on peut basculer. Une seule langue : pas de bascule. */
        val languages: List<AppLanguage>,
        val shownLanguage: AppLanguage,
        val prompt: String,
        val options: List<OptionUi>,
        val selectedId: String?,
        /** `null` tant que la réponse n'est pas validée. */
        val correction: CorrectionUi?,
    ) : QuizUiState
}

/**
 * Le quiz d'un thème : les questions sans réponse, mélangées, puis la correction après chaque réponse.
 * Chaque réponse validée est enregistrée tout de suite, pour reprendre plus tard au même endroit.
 */
@HiltViewModel
class QuizViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val study: StudyRepository,
    private val content: ContentRepository,
    private val progress: ProgressRepository,
    private val random: Random,
) : ViewModel() {
    private val themeId: String = checkNotNull(savedStateHandle[Routes.THEME_ID])

    private val _state = MutableStateFlow<QuizUiState>(QuizUiState.Loading)
    val state: StateFlow<QuizUiState> = _state.asStateFlow()

    private class Session(
        val themeTitle: String,
        val total: Int,
        val alreadyAnswered: Int,
        val items: List<QuizItem>,
        val languages: List<AppLanguage>,
        val questions: Map<AppLanguage, Map<String, PackQuestion>>,
    )

    private var session: Session? = null
    private var index = 0
    private var shownLanguage = AppLanguage.Default
    private var selectedId: String? = null
    private var correction: CorrectionUi? = null
    private var saving = false

    init {
        viewModelScope.launch { start() }
    }

    private suspend fun start() {
        try {
            val language = study.currentLanguage()
            val theme = content.theme(language.tag, themeId)
            if (theme == null) {
                _state.value = QuizUiState.Error
                return
            }
            // Le test se passe en néerlandais ou avec un interprète : on peut toujours lire la question en néerlandais.
            val languages = listOf(language, AppLanguage.Dutch).distinct()
            val questions = languages.associateWith { shown ->
                val source = if (shown == language) theme else content.theme(shown.tag, themeId)
                source?.questions.orEmpty().associateBy { it.id }
            }
            val answered = progress.answersOf(themeId).mapTo(HashSet()) { it.questionId }
            val known = theme.questions.mapTo(HashSet()) { it.id }
            val items = QuizEngine.plan(theme.questions, answered, random)
            session = Session(
                themeTitle = theme.title,
                total = theme.questions.size,
                alreadyAnswered = answered.count { it in known },
                items = items,
                languages = languages.filter { shown -> items.all { it.questionId in questions[shown].orEmpty() } },
                questions = questions,
            )
            shownLanguage = language
            index = 0
            publish()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = QuizUiState.Error
        }
    }

    fun select(optionId: String) {
        if (correction != null || saving) return
        selectedId = optionId
        publish()
    }

    fun showIn(language: AppLanguage) {
        val current = session ?: return
        if (language !in current.languages) return
        shownLanguage = language
        publish()
    }

    fun validate() {
        val current = session ?: return
        val item = current.items.getOrNull(index) ?: return
        val chosen = selectedId ?: return
        if (correction != null || saving) return
        saving = true
        viewModelScope.launch {
            try {
                val correct = item.isCorrect(chosen)
                // D'abord l'enregistrement, ensuite la correction : le résultat lu plus tard est complet.
                progress.record(themeId, item.questionId, chosen, correct)
                correction = CorrectionUi(
                    correct = correct,
                    answerId = item.answerId,
                    answerLetter = item.answerLetter,
                    explanation = "",
                    sources = emptyList(),
                    remaining = current.items.size - index - 1,
                )
                publish()
            } finally {
                saving = false
            }
        }
    }

    fun next() {
        val current = session ?: return
        if (correction == null) return
        index++
        selectedId = null
        correction = null
        if (index >= current.items.size) _state.value = QuizUiState.Finished(themeId) else publish()
    }

    private fun publish() {
        val current = session ?: return
        val item = current.items.getOrNull(index)
        if (item == null) {
            _state.value = QuizUiState.Finished(themeId)
            return
        }
        val question = current.questions[shownLanguage]?.get(item.questionId)
        if (question == null) {
            _state.value = QuizUiState.Error
            return
        }
        val texts = question.options.associate { it.id to it.text }
        _state.value = QuizUiState.Question(
            themeId = themeId,
            themeTitle = current.themeTitle,
            questionId = item.questionId,
            position = current.alreadyAnswered + index + 1,
            total = current.total,
            languages = current.languages,
            shownLanguage = shownLanguage,
            prompt = question.prompt,
            options = item.optionOrder.map { id -> OptionUi(id, item.letterOf(id), texts[id].orEmpty()) },
            selectedId = selectedId,
            // L'explication suit la langue affichée, comme la question.
            correction = correction?.copy(explanation = question.explanation, sources = question.sources),
        )
    }
}
