package com.demo.proctor

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 简单的事件总线，用于在 Service 和 UI 之间传递检测事件。
 */
object ProctorEventBus {
    private val _events = MutableSharedFlow<LogEntry>(replay = 0, extraBufferCapacity = 64)
    val events: SharedFlow<LogEntry> = _events

    private val _serviceState = MutableStateFlow(false)
    val serviceState: StateFlow<Boolean> = _serviceState

    suspend fun emit(event: LogEntry) {
        _events.emit(event)
    }

    fun setServiceState(running: Boolean) {
        _serviceState.value = running
    }
}
