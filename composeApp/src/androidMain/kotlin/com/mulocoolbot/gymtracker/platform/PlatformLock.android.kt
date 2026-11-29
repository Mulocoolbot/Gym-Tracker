package com.mulocoolbot.gymtracker.platform

internal actual class PlatformLock actual constructor()

internal actual fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T =
    synchronized(lock) { block() }
