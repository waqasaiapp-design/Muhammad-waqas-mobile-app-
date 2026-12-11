package com.example.data.local

import kotlinx.coroutines.flow.Flow

class SecurityEventRepository(private val dao: SecurityEventDao) {

    val allEvents: Flow<List<SecurityEventEntity>> = dao.observeAllEvents()
    val latestEvent: Flow<SecurityEventEntity?> = dao.observeLatestEvent()

    suspend fun logEvent(
        eventType: SecurityEventType,
        title: String,
        details: String,
        mode: SecurityMode? = null,
        authMethod: String? = null,
        authSuccess: Boolean? = null,
        alarmStartTime: Long? = null,
        alarmStopTime: Long? = null
    ) {
        dao.insertEvent(
            SecurityEventEntity(
                eventType = eventType,
                mode = mode,
                title = title,
                details = details,
                authMethod = authMethod,
                authSuccess = authSuccess,
                alarmStartTime = alarmStartTime,
                alarmStopTime = alarmStopTime,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearAll() {
        dao.clearAllEvents()
    }

    suspend fun pruneOlderThanDays(days: Int) {
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        dao.deleteOlderThan(cutoff)
    }
}
