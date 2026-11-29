package com.mulocoolbot.gymtracker.platform

import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.mulocoolbot.gymtracker.data.local.GymDatabase
import com.mulocoolbot.gymtracker.data.local.MIGRATION_1_2
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

expect fun createGymDatabaseBuilder(): RoomDatabase.Builder<GymDatabase>

fun configureGymDatabaseBuilder(
    builder: RoomDatabase.Builder<GymDatabase>,
    queryContext: CoroutineContext = Dispatchers.IO
): GymDatabase = builder
    .addMigrations(MIGRATION_1_2)
    .setDriver(BundledSQLiteDriver())
    .setQueryCoroutineContext(queryContext)
    .fallbackToDestructiveMigration(dropAllTables = true)
    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
    .build()

fun buildGymDatabase(): GymDatabase = configureGymDatabaseBuilder(createGymDatabaseBuilder())

object GymDatabaseProvider {
    val instance: GymDatabase by lazy { buildGymDatabase() }
}
