package com.mulocoolbot.gymtracker.platform

import android.content.Context
import android.content.ContextWrapper
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mulocoolbot.gymtracker.data.local.GymDatabase
import com.mulocoolbot.gymtracker.data.local.GymDatabaseConstructor
import java.io.File
import java.nio.file.Files

private val unitTestContext: Context by lazy {
    val baseDir = Files.createTempDirectory("gymtracker_unit_ctx").toFile()
    object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getFilesDir(): File = baseDir
        override fun getCacheDir(): File = File(baseDir, "cache").apply { mkdirs() }
        override fun getDatabasePath(name: String): File = File(name)
    }
}

actual fun createTestPreferencesPath(name: String): String {
    val dir = Files.createTempDirectory("gymtracker_test_prefs").toFile()
    return dir.resolve(name).absolutePath
}

actual fun createTestDatabasePath(name: String): String {
    val dir = Files.createTempDirectory("gymtracker_test_db").toFile()
    return dir.resolve(name).absolutePath
}

actual fun createTestDatabaseBuilder(path: String): RoomDatabase.Builder<GymDatabase> {
    val dbFile = File(path)
    dbFile.parentFile?.mkdirs()
    return Room.databaseBuilder<GymDatabase>(
        context = unitTestContext,
        name = dbFile.absolutePath,
        factory = GymDatabaseConstructor::initialize
    )
}

actual fun writeRawBytesToPath(path: String, bytes: ByteArray) {
    val file = File(path)
    file.parentFile?.mkdirs()
    file.writeBytes(bytes)
}
