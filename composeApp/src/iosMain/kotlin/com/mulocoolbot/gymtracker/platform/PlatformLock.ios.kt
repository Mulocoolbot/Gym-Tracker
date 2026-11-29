package com.mulocoolbot.gymtracker.platform

import platform.Foundation.NSRecursiveLock

internal actual class PlatformLock actual constructor() {
    val nativeLock = NSRecursiveLock()
}

internal actual fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T {
    lock.nativeLock.lock()
    return try {
        block()
    } finally {
        lock.nativeLock.unlock()
    }
}
