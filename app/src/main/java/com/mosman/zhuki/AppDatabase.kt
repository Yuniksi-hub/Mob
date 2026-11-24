package com.mosman.zhuki

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val fullName: String,
    val gender: String,
    val course: String,
    val difficulty: Int,
    val birthDate: String,
    val zodiac: String
)

@Entity(tableName = "records")
data class RecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val playerName: String,
    val score: Int,
    val difficulty: Int,
    val dateMillis: Long
)

@Dao
interface AppDao {
    @Query("SELECT * FROM players ORDER BY fullName")
    fun allPlayers(): Flow<List<PlayerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlayer(player: PlayerEntity): Long

    @Update
    suspend fun updatePlayer(player: PlayerEntity)

    @Query("SELECT * FROM records ORDER BY difficulty DESC, score DESC")
    fun rankedRecords(): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE playerName = :name LIMIT 1")
    suspend fun recordByName(name: String): RecordEntity?

    @Insert
    suspend fun insertRecord(record: RecordEntity)

    @Update
    suspend fun updateRecord(record: RecordEntity)

    @Query("DELETE FROM records WHERE id = :id")
    suspend fun deleteRecord(id: Int)

    @Query("""
        DELETE FROM records WHERE EXISTS (
            SELECT 1 FROM records AS r2
            WHERE r2.playerName = records.playerName
              AND (
                  r2.difficulty > records.difficulty
                  OR (r2.difficulty = records.difficulty AND r2.score > records.score)
                  OR (r2.difficulty = records.difficulty AND r2.score = records.score AND r2.id < records.id)
              )
        )
    """)
    suspend fun deleteWorseDuplicates()
}

@Database(entities = [PlayerEntity::class, RecordEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "zhuki.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}

suspend fun saveOrImprove(dao: AppDao, record: RecordEntity) {
    val old = dao.recordByName(record.playerName)
    if (old == null) {
        dao.insertRecord(record)
        return
    }
    val better = record.difficulty > old.difficulty ||
            (record.difficulty == old.difficulty && record.score > old.score)
    if (better) dao.updateRecord(record.copy(id = old.id))
}

object Session {
    var currentPlayer: PlayerEntity? = null
}