package com.mulocoolbot.gymtracker.platform

import androidx.room.RoomDatabase
import com.mulocoolbot.gymtracker.data.local.GymDatabase

expect fun createTestPreferencesPath(name: String): String

expect fun createTestDatabasePath(name: String): String

expect fun createTestDatabaseBuilder(path: String): RoomDatabase.Builder<GymDatabase>

expect fun writeRawBytesToPath(path: String, bytes: ByteArray)
