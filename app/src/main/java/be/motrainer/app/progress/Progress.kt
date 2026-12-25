package be.motrainer.app.progress

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** La dernière réponse donnée à une question. Une seule ligne par question. */
@Entity(tableName = "answers")
data class AnswerEntity(
    @PrimaryKey val questionId: String,
    val themeId: String,
    val chosenOptionId: String,
    val correct: Boolean,
    val answeredAt: Long,
)

@Dao
interface AnswerDao {
    @Query("SELECT * FROM answers")
    fun observeAll(): Flow<List<AnswerEntity>>

    @Query("SELECT * FROM answers WHERE themeId = :themeId")
    suspend fun forTheme(themeId: String): List<AnswerEntity>

    @Upsert
    suspend fun upsert(answer: AnswerEntity)

    @Query("DELETE FROM answers WHERE themeId = :themeId")
    suspend fun clearTheme(themeId: String)
}

// TODO avant la première version publiée : exportSchema = true et un dossier de schémas, pour tester les migrations.
@Database(entities = [AnswerEntity::class], version = 1, exportSchema = false)
abstract class ProgressDatabase : RoomDatabase() {
    abstract fun answerDao(): AnswerDao

    companion object {
        const val FILE_NAME = "progress.db"
    }
}
