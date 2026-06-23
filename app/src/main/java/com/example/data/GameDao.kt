package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM user_stats WHERE id = 1 LIMIT 1")
    fun getUserStatsFlow(): Flow<UserStats?>

    @Query("SELECT * FROM user_stats WHERE id = 1 LIMIT 1")
    suspend fun getUserStatsDirect(): UserStats?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateUserStats(stats: UserStats)

    @Query("SELECT * FROM level_records WHERE levelId = :levelId LIMIT 1")
    fun getLevelRecordFlow(levelId: Int): Flow<LevelRecord?>

    @Query("SELECT * FROM level_records")
    fun getAllLevelRecordsFlow(): Flow<List<LevelRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLevelRecord(record: LevelRecord)
}
