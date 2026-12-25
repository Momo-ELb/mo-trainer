package be.motrainer.app.progress

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

fun interface Clock {
    fun now(): Long
}

/** La progression reste sur l'appareil : aucune donnée n'est envoyée ailleurs. */
@Singleton
class ProgressRepository @Inject constructor(
    private val dao: AnswerDao,
    private val clock: Clock,
) {
    fun answers(): Flow<List<AnswerEntity>> = dao.observeAll()

    suspend fun answersOf(themeId: String): List<AnswerEntity> = dao.forTheme(themeId)

    suspend fun record(themeId: String, questionId: String, chosenOptionId: String, correct: Boolean) {
        dao.upsert(
            AnswerEntity(
                questionId = questionId,
                themeId = themeId,
                chosenOptionId = chosenOptionId,
                correct = correct,
                answeredAt = clock.now(),
            ),
        )
    }

    suspend fun restart(themeId: String) = dao.clearTheme(themeId)
}
