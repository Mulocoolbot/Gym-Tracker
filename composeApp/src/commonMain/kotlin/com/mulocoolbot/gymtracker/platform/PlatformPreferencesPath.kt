package com.mulocoolbot.gymtracker.platform

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import okio.Path.Companion.toPath

expect fun getAuthPreferencesPath(): String

private val preferencesRegistryLock = PlatformLock()
private val preferencesRegistry = mutableMapOf<String, DataStore<Preferences>>()

fun createAuthPreferencesDataStore(
    producePath: () -> String = ::getAuthPreferencesPath
): DataStore<Preferences> {
    val normalizedPath = producePath().toPath().normalized()
    val key = normalizedPath.toString()
    return withPlatformLock(preferencesRegistryLock) {
        preferencesRegistry.getOrPut(key) {
            PreferenceDataStoreFactory.createWithPath(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { normalizedPath }
            )
        }
    }
}

object AuthPreferencesProvider {
    val instance: DataStore<Preferences> by lazy { createAuthPreferencesDataStore() }
}
