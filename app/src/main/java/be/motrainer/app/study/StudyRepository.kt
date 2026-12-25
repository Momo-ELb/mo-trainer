package be.motrainer.app.study

import be.motrainer.app.content.ContentRepository
import be.motrainer.app.content.Pack
import be.motrainer.app.progress.AnswerEntity
import be.motrainer.app.progress.ProgressRepository
import be.motrainer.app.quiz.QuizEngine
import be.motrainer.app.settings.AppLanguage
import be.motrainer.app.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeStatus { NotStarted, InProgress, Done }

/** Où en est la personne dans un thème. */
data class ThemeProgress(
    val themeId: String,
    val title: String,
    val total: Int,
    val answered: Int,
    val correct: Int,
    /** Moment de la dernière réponse dans ce thème, ou `null` s'il n'est pas commencé. */
    val lastAnsweredAt: Long?,
) {
    val status: ThemeStatus
        get() = when {
            answered <= 0 -> ThemeStatus.NotStarted
            answered >= total -> ThemeStatus.Done
            else -> ThemeStatus.InProgress
        }
}

/** L'ensemble des thèmes, avec les totaux affichés à l'accueil. */
data class StudyOverview(val themes: List<ThemeProgress>) {
    val themesStarted: Int get() = themes.count { it.status != ThemeStatus.NotStarted }
    val questionsAnswered: Int get() = themes.sumOf { it.answered }
    val questionsTotal: Int get() = themes.sumOf { it.total }

    /** Part des questions déjà faites, de 0 à 100. */
    val percentAnswered: Int get() = if (questionsTotal == 0) 0 else questionsAnswered * 100 / questionsTotal

    /**
     * Le thème proposé à l'accueil : le dernier thème en cours, sinon le premier pas encore commencé,
     * sinon le premier thème (tout est terminé).
     */
    val suggested: ThemeProgress?
        get() = themes.filter { it.status == ThemeStatus.InProgress }.maxByOrNull { it.lastAnsweredAt ?: 0L }
            ?: themes.firstOrNull { it.status == ThemeStatus.NotStarted }
            ?: themes.firstOrNull()
}

fun overviewOf(pack: Pack, answers: List<AnswerEntity>): StudyOverview {
    val byTheme = answers.groupBy { it.themeId }
    val themes = pack.themes.sortedBy { it.order }.map { theme ->
        val themeAnswers = byTheme[theme.id].orEmpty()
        val score = QuizEngine.score(theme.questions, themeAnswers.associate { it.questionId to it.chosenOptionId })
        val known = theme.questions.mapTo(HashSet()) { it.id }
        ThemeProgress(
            themeId = theme.id,
            title = theme.title,
            total = score.total,
            answered = score.answered,
            correct = score.correct,
            lastAnsweredAt = themeAnswers.filter { it.questionId in known }.maxOfOrNull { it.answeredAt },
        )
    }
    return StudyOverview(themes)
}

@Singleton
class StudyRepository @Inject constructor(
    private val settings: SettingsRepository,
    private val content: ContentRepository,
    private val progress: ProgressRepository,
) {
    /** La langue de l'app, ou le néerlandais tant que rien n'est choisi. */
    val language: Flow<AppLanguage> = settings.language.map { it ?: AppLanguage.Default }

    suspend fun currentLanguage(): AppLanguage = language.first()

    fun overview(): Flow<StudyOverview> =
        combine(language, progress.answers()) { language, answers ->
            overviewOf(content.pack(language.tag), answers)
        }
}
