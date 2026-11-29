package com.mulocoolbot.gymtracker.platform

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class TestViewModelScope {
    val store = ViewModelStore()
    private var nextId = 0

    fun nextKey(prefix: String): String = "${prefix}_${nextId++}"

    inline fun <reified T : ViewModel> register(crossinline create: () -> T): T {
        val key = nextKey(T::class.simpleName ?: "vm")
        return ViewModelProvider.create(
            store = store,
            factory = viewModelFactory { initializer { create() } }
        )[key, T::class]
    }

    fun clear() {
        store.clear()
    }
}
