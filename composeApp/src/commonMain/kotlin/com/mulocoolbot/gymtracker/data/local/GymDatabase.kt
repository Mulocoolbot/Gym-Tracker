package com.mulocoolbot.gymtracker.data.local

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [
        UserProfileEntity::class,
        WorkoutPlanEntity::class,
        ExerciseHistoryEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class
    ],
    version = 2,
    exportSchema = true
)
@ConstructedBy(GymDatabaseConstructor::class)
abstract class GymDatabase : RoomDatabase() {
    abstract fun gymDao(): GymDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object GymDatabaseConstructor : RoomDatabaseConstructor<GymDatabase> {
    override fun initialize(): GymDatabase
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `user_profile` (`uid` TEXT NOT NULL, `name` TEXT NOT NULL, `birthDateMillis` INTEGER NOT NULL, `heightCm` REAL NOT NULL, `weightKg` REAL NOT NULL, `currentStreak` INTEGER NOT NULL, `consecutiveMissed` INTEGER NOT NULL, `lastWorkoutEpochDay` INTEGER, `isGoogleLinked` INTEGER NOT NULL, `isEmailLinked` INTEGER NOT NULL, PRIMARY KEY(`uid`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_plan` (`dayOfWeek` INTEGER NOT NULL, `isRestDay` INTEGER NOT NULL, `planName` TEXT NOT NULL, PRIMARY KEY(`dayOfWeek`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_history` (`normalizedName` TEXT NOT NULL, `muscleGroup` TEXT NOT NULL, `lastUsedMillis` INTEGER NOT NULL, PRIMARY KEY(`normalizedName`))"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_session` (`sessionId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dateEpochDay` INTEGER NOT NULL, `planName` TEXT NOT NULL, `startTimeMillis` INTEGER NOT NULL, `endTimeMillis` INTEGER, `caloriesBurned` INTEGER NOT NULL)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_set` (`setId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `exerciseName` TEXT NOT NULL, `setType` TEXT NOT NULL, `setOrder` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, `e1rm` REAL NOT NULL, `timestampMillis` INTEGER NOT NULL, FOREIGN KEY(`sessionId`) REFERENCES `workout_session`(`sessionId`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_workout_set_sessionId` ON `workout_set` (`sessionId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_workout_set_exerciseName` ON `workout_set` (`exerciseName`)"
        )
    }
}
