package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_stats")
data class UserStats(
    @PrimaryKey val id: Int = 1,
    val coins: Int = 500, // Starts with some coins for classic arcade vibe
    val consecutiveDays: Int = 0,
    val lastClaimedTimestamp: Long = 0,
    val highestLevelUnlocked: Int = 1,
    val arcadeHighScore: Int = 0,
    val colorblindMode: Boolean = false,
    val fireballsCount: Int = 2,
    val bombsCount: Int = 2,
    val lasersCount: Int = 2
)

@Entity(tableName = "level_records")
data class LevelRecord(
    @PrimaryKey val levelId: Int,
    val stars: Int,
    val highScore: Int
)
