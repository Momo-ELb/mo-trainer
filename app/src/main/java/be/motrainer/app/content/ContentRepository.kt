package be.motrainer.app.content

import android.content.res.AssetManager
import be.motrainer.app.di.IoDispatcher
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** D'où viennent les fichiers de contenu. Dans l'app : le dossier `assets/content`. */
fun interface PackSource {
    fun read(name: String): String
}

class AssetPackSource(private val assets: AssetManager) : PackSource {
    override fun read(name: String): String =
        assets.open("$FOLDER/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }

    private companion object {
        const val FOLDER = "content"
    }
}

class MissingPackException(language: String) : Exception("Pas de pack de contenu pour la langue « $language »")

/** Lit les packs embarqués et les garde en mémoire : un pack n'est lu qu'une fois. */
@Singleton
class ContentRepository @Inject constructor(
    private val source: PackSource,
    private val json: Json,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    private val mutex = Mutex()
    private var manifest: Manifest? = null
    private val packs = mutableMapOf<String, Pack>()

    suspend fun manifest(): Manifest = mutex.withLock { loadManifest() }

    /** Les langues qui ont un pack, dans l'ordre du manifeste. */
    suspend fun languages(): List<String> = manifest().packs.map { it.language }

    suspend fun pack(language: String): Pack = mutex.withLock {
        packs[language] ?: run {
            val entry = loadManifest().packs.firstOrNull { it.language == language }
                ?: throw MissingPackException(language)
            val pack = withContext(io) { json.decodeFromString<Pack>(source.read(entry.file)) }
            packs[language] = pack
            pack
        }
    }

    suspend fun theme(language: String, themeId: String): PackTheme? =
        pack(language).themes.firstOrNull { it.id == themeId }

    private suspend fun loadManifest(): Manifest =
        manifest ?: withContext(io) { json.decodeFromString<Manifest>(source.read(MANIFEST)) }
            .also { manifest = it }

    private companion object {
        const val MANIFEST = "manifest.json"
    }
}
