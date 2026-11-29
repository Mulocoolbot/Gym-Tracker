package com.mulocoolbot.gymtracker.platform

import androidx.room.Room
import androidx.room.RoomDatabase
import com.mulocoolbot.gymtracker.data.local.GymDatabase
import com.mulocoolbot.gymtracker.data.local.GymDatabaseConstructor

actual fun createGymDatabaseBuilder(): RoomDatabase.Builder<GymDatabase> {
    val context = AndroidPlatformContext.requireContext()
    val dbFile = context.getDatabasePath("gym_tracker.db")
    dbFile.parentFile?.mkdirs()
    return Room.databaseBuilder<GymDatabase>(
        context = context,
        name = dbFile.absolutePath,
        factory = GymDatabaseConstructor::initialize
    )
}
