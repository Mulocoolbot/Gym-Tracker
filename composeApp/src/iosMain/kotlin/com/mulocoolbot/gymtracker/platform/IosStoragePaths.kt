@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.mulocoolbot.gymtracker.platform

import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal fun iosDocumentDirectory(): String {
    val fileManager = NSFileManager.defaultManager
    val url = fileManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null
    )
    val path = requireNotNull(url?.path) { "Unable to resolve iOS NSDocumentDirectory" }
    fileManager.createDirectoryAtPath(
        path = path,
        withIntermediateDirectories = true,
        attributes = null,
        error = null
    )
    return path
}
