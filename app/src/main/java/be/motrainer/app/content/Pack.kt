package be.motrainer.app.content

import kotlinx.serialization.Serializable

/**
 * Un pack de contenu pour une langue, tel que le produit `python -m mo_content build`.
 * Le format est décrit par `content/schema/pack.schema.json`.
 */
@Serializable
data class Pack(
    val schemaVersion: Int,
    val contentVersion: Int,
    val language: String,
    val themes: List<PackTheme>,
)

@Serializable
data class PackTheme(
    val id: String,
    val slug: String,
    val order: Int,
    val title: String,
    val summary: String,
    val objectives: List<PackObjective> = emptyList(),
    val lessons: List<PackLesson>,
    val questions: List<PackQuestion>,
)

@Serializable
data class PackObjective(
    val id: String,
    val title: String,
)

@Serializable
data class PackLesson(
    val id: String,
    val objective: String,
    val title: String,
    val points: List<LessonPoint>,
    val sources: List<SourceRef>,
    val verifiedOn: String,
)

/** [term] est le mot néerlandais à retenir, [termGloss] sa traduction dans la langue du pack. */
@Serializable
data class LessonPoint(
    val text: String,
    val term: String? = null,
    val termGloss: String? = null,
)

@Serializable
data class SourceRef(
    val title: String,
    val url: String,
)

@Serializable
data class PackQuestion(
    val id: String,
    val objective: String,
    val kind: String,
    val scope: String,
    val prompt: String,
    val options: List<PackOption>,
    val answer: String,
    val explanation: String,
    val sources: List<SourceRef>,
    val verifiedOn: String,
) {
    val isValues: Boolean get() = kind == KIND_VALUES

    companion object {
        const val KIND_VALUES = "values"
    }
}

@Serializable
data class PackOption(
    val id: String,
    val text: String,
)

/** `manifest.json` : la liste des packs livrés et leur version. */
@Serializable
data class Manifest(
    val schemaVersion: Int,
    val contentVersion: Int,
    val packs: List<ManifestPack>,
)

@Serializable
data class ManifestPack(
    val language: String,
    val file: String,
    val sha256: String,
    val bytes: Long = 0,
    val themes: Int = 0,
    val lessons: Int = 0,
    val questions: Int = 0,
)
