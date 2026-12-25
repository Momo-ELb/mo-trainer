package be.motrainer.app.quiz

import be.motrainer.app.content.PackQuestion
import kotlin.random.Random

/**
 * Une question prête à être posée : les réponses sont déjà mélangées.
 * Les lettres A, B, C suivent l'ordre d'affichage, pas l'ordre du fichier de contenu.
 */
data class QuizItem(
    val questionId: String,
    val optionOrder: List<String>,
    val answerId: String,
) {
    fun letterOf(optionId: String): String {
        val index = optionOrder.indexOf(optionId)
        require(index >= 0) { "Réponse inconnue pour $questionId : $optionId" }
        return ('A' + index).toString()
    }

    val answerLetter: String get() = letterOf(answerId)

    fun isCorrect(optionId: String): Boolean = optionId == answerId
}

/** Le bilan d'un thème à partir des réponses enregistrées. */
data class ThemeScore(
    val total: Int,
    val answered: Int,
    val correct: Int,
    /** Les questions ratées, dans l'ordre du thème. */
    val wrongQuestionIds: List<String>,
) {
    val isComplete: Boolean get() = total > 0 && answered >= total

    /** Part de bonnes réponses sur tout le thème, de 0 à 100, arrondie vers le bas. */
    val percent: Int get() = if (total == 0) 0 else correct * 100 / total
}

object QuizEngine {

    /**
     * Les questions qui restent à poser dans un thème, dans un ordre mélangé.
     * Une question déjà répondue ([answeredIds]) n'est pas reposée : on reprend là où on s'est arrêté.
     */
    fun plan(questions: List<PackQuestion>, answeredIds: Set<String>, random: Random): List<QuizItem> =
        questions
            .filter { it.id !in answeredIds }
            .shuffled(random)
            .map { question ->
                QuizItem(
                    questionId = question.id,
                    optionOrder = question.options.map { it.id }.shuffled(random),
                    answerId = question.answer,
                )
            }

    /**
     * [chosenByQuestion] : pour chaque question répondue, la réponse choisie.
     * Une réponse à une question qui n'existe plus dans le thème est ignorée.
     */
    fun score(questions: List<PackQuestion>, chosenByQuestion: Map<String, String>): ThemeScore {
        var answered = 0
        var correct = 0
        val wrong = mutableListOf<String>()
        for (question in questions) {
            val chosen = chosenByQuestion[question.id] ?: continue
            answered++
            if (chosen == question.answer) correct++ else wrong += question.id
        }
        return ThemeScore(total = questions.size, answered = answered, correct = correct, wrongQuestionIds = wrong)
    }
}
