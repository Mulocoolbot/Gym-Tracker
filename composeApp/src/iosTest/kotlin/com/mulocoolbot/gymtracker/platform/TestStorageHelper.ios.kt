@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.mulocoolbot.gymtracker.platform

import androidx.room.Room
import androidx.room.RoomDatabase
import com.mulocoolbot.gymtracker.data.local.GymDatabase
import com.mulocoolbot.gymtracker.data.local.GymDatabaseConstructor
import kotlin.random.Random
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.create
import platform.Foundation.stringByDeletingLastPathComponent
import platform.Foundation.writeToFile

actual fun createTestPreferencesPath(name: String): String {
    val base = NSTemporaryDirectory().trimEnd('/')
    val suffix = Random.nextInt(100_000, 999_999)
    return "$base/${suffix}_$name"
}

actual fun createTestDatabasePath(name: String): String {
    val base = NSTemporaryDirectory().trimEnd('/')
    val suffix = Random.nextInt(100_000, 999_999)
    return "$base/${suffix}_$name"
}

actual fun createTestDatabaseBuilder(path: String): RoomDatabase.Builder<GymDatabase> {
    return Room.databaseBuilder<GymDatabase>(
        name = path,
        factory = GymDatabaseConstructor::initialize
    )
}

actual fun writeRawBytesToPath(path: String, bytes: ByteArray) {
    val nsPath = path as NSString
    val parent = nsPath.stringByDeletingLastPathComponent
    if (parent.isNotEmpty()) {
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = parent,
            withIntermediateDirectories = true,
            attributes = null,
            error = null
        )
    }
    if (bytes.isEmpty()) {
        NSData.create(bytes = null, length = 0u).writeToFile(path, atomically = true)
    } else {
        bytes.usePinned { pinned ->
            val data = NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
            data.writeToFile(path, atomically = true)
        }
    }
}
