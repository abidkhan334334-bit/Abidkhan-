package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val gameDao: GameDao) {

    val userStats: Flow<UserStats> = gameDao.getUserStatsFlow().map { it ?: UserStats() }
    val allLevelRecords: Flow<List<LevelRecord>> = gameDao.getAllLevelRecordsFlow()

    suspend fun getOrInitializeStats(): UserStats {
        val existing = gameDao.getUserStatsDirect()
        if (existing == null) {
            val defaultStats = UserStats()
            gameDao.insertOrUpdateUserStats(defaultStats)
            return defaultStats
        }
        return existing
    }

    suspend fun saveStats(stats: UserStats) {
        gameDao.insertOrUpdateUserStats(stats)
    }

    suspend fun saveLevelRecord(record: LevelRecord) {
        gameDao.insertLevelRecord(record)
    }

    fun getLevelRecordFlow(levelId: Int): Flow<LevelRecord?> {
        return gameDao.getLevelRecordFlow(levelId)
    }
}
