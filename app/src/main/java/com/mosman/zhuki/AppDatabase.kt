package com.mosman.zhuki

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

@Entity(tableName = "challenges", primaryKeys = ["dateKey", "playerName"])
data class ChallengeRecord(
    val dateKey: Int,
    val playerName: String,
    val completedAt: Long,
    val targetName: String,
    val targetCount: Int,
    val ruleId: Int
)

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS challenges (" +
                    "dateKey INTEGER NOT NULL, " +
                    "playerName TEXT NOT NULL, " +
                    "completedAt INTEGER NOT NULL, " +
                    "targetName TEXT NOT NULL, " +
                    "targetCount INTEGER NOT NULL, " +
                    "ruleId INTEGER NOT NULL, " +
                    "PRIMARY KEY(dateKey, playerName))"
        )
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS challenges")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS challenges (" +
                    "dateKey INTEGER NOT NULL, " +
                    "playerName TEXT NOT NULL, " +
                    "completedAt INTEGER NOT NULL, " +
                    "targetName TEXT NOT NULL, " +
                    "targetCount INTEGER NOT NULL, " +
                    "ruleId INTEGER NOT NULL, " +
                    "PRIMARY KEY(dateKey, playerName))"
        )
    }
}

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

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChallenge(rec: ChallengeRecord)

    @Query("SELECT * FROM challenges WHERE dateKey = :key AND playerName = :name LIMIT 1")
    suspend fun challengeByDate(key: Int, name: String): ChallengeRecord?

    @Query("SELECT completedAt FROM challenges WHERE playerName = :name")
    suspend fun challengeCompletedAt(name: String): List<Long>

    @Query("SELECT COUNT(*) FROM challenges WHERE playerName = :name")
    suspend fun challengesDone(name: String): Int
}

@Database(
    entities = [PlayerEntity::class, RecordEntity::class, ChallengeRecord::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "zhuki.db")
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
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