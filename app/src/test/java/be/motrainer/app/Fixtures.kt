package be.motrainer.app

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import be.motrainer.app.content.LessonPoint
import be.motrainer.app.content.Manifest
import be.motrainer.app.content.ManifestPack
import be.motrainer.app.content.Pack
import be.motrainer.app.content.PackLesson
import be.motrainer.app.content.PackOption
import be.motrainer.app.content.PackQuestion
import be.motrainer.app.content.PackSource
import be.motrainer.app.content.PackTheme
import be.motrainer.app.content.SourceRef
import be.motrainer.app.progress.AnswerDao
import be.motrainer.app.progress.AnswerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.Json

// Petits contenus et doublures en mémoire pour les tests qui ne lisent pas les vrais packs.

val TestJson = Json { ignoreUnknownKeys = true }

private val Source = SourceRef("Vlaanderen.be", "https://www.vlaanderen.be/inburgering")

/** Une question à trois réponses a, b, c. [prefix] distingue les langues : « fr vraag Q1 ». */
fun question(id: String, answer: String = "a", prefix: String = "nl", kind: String = "practical") = PackQuestion(
    id = id,
    objective = "T1",
    kind = kind,
    scope = "VL",
    prompt = "$prefix vraag $id",
    options = listOf("a", "b", "c").map { PackOption(it, "$prefix antwoord $id-$it") },
    answer = answer,
    explanation = "$prefix uitleg $id",
    sources = listOf(Source),
    verifiedOn = "2026-12-24",
)

fun theme(id: String, order: Int, questions: List<PackQuestion>, prefix: String = "nl") = PackTheme(
    id = id,
    slug = id.lowercase(),
    order = order,
    title = "$prefix thema $id",
    summary = "$prefix samenvatting $id",
    lessons = listOf(
        PackLesson(
            id = "$id-L01",
            objective = "T1",
            title = "$prefix fiche $id",
            points = listOf(LessonPoint("$prefix punt", term = "het woord", termGloss = "le mot")),
            sources = listOf(Source),
            verifiedOn = "2026-12-24",
        ),
    ),
    questions = questions,
)

fun pack(language: String, themes: List<PackTheme>) =
    Pack(schemaVersion = 1, contentVersion = 1, language = language, themes = themes)

/** Sert des packs depuis la mémoire, sous la même forme que le dossier `assets/content`. */
class FakePackSource(packs: List<Pack>) : PackSource {
    private val files: Map<String, String> = buildMap {
        put(
            "manifest.json",
            TestJson.encodeToString(
                Manifest(
                    schemaVersion = 1,
                    contentVersion = 1,
                    packs = packs.map { ManifestPack(language = it.language, file = "${it.language}.json", sha256 = "") },
                ),
            ),
        )
        for (pack in packs) put("${pack.language}.json", TestJson.encodeToString(pack))
    }

    var reads = 0
        private set

    override fun read(name: String): String {
        reads++
        return files[name] ?: error("Fichier de contenu absent : $name")
    }
}

class FakeAnswerDao : AnswerDao {
    private val rows = MutableStateFlow<List<AnswerEntity>>(emptyList())

    override fun observeAll(): Flow<List<AnswerEntity>> = rows

    override suspend fun forTheme(themeId: String): List<AnswerEntity> = rows.value.filter { it.themeId == themeId }

    override suspend fun upsert(answer: AnswerEntity) {
        rows.value = rows.value.filterNot { it.questionId == answer.questionId } + answer
    }

    override suspend fun clearTheme(themeId: String) {
        rows.value = rows.value.filterNot { it.themeId == themeId }
    }
}

class InMemoryPreferences : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val updated = transform(state.value)
        state.value = updated
        return updated
    }
}
