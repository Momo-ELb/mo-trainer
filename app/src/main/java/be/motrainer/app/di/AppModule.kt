package be.motrainer.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import be.motrainer.app.content.AssetPackSource
import be.motrainer.app.content.PackSource
import be.motrainer.app.progress.AnswerDao
import be.motrainer.app.progress.Clock
import be.motrainer.app.progress.ProgressDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun packSource(@ApplicationContext context: Context): PackSource = AssetPackSource(context.assets)

    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): ProgressDatabase =
        Room.databaseBuilder(context, ProgressDatabase::class.java, ProgressDatabase.FILE_NAME).build()

    @Provides
    fun answerDao(database: ProgressDatabase): AnswerDao = database.answerDao()

    @Provides
    @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    fun clock(): Clock = Clock { System.currentTimeMillis() }

    @Provides
    fun random(): Random = Random.Default
}
