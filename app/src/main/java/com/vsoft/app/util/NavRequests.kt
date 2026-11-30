package com.vsoft.app.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One-shot "please open this screen" request (e.g. from a notification tap), consumed by MainScaffold. */
object NavRequests {
    private val _route = MutableStateFlow<String?>(null)
    val route: StateFlow<String?> = _route.asStateFlow()

    fun request(route: String) {
        _route.value = route
    }

    fun consume(route: String) {
        _route.compareAndSet(route, null)
    }
}
