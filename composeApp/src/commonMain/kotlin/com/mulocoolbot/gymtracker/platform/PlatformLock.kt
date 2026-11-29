package com.mulocoolbot.gymtracker.platform

internal expect class PlatformLock()

internal expect fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T
