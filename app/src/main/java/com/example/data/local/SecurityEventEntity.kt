package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class SecurityMode {
    SCREEN_OFF,
    TABLE_MOTION,
    SMARTWATCH,
    FACE_VOICE
}

enum class SecurityEventType {
    SCREEN_OFF,
    LOCK_STATE,
    MOVEMENT_ALERT,
    SMARTWATCH_DISCONNECT,
    ALARM_STARTED,
    ALARM_STOPPED,
    AUTH_SUCCESS,
    AUTH_FAILED,
    MODE_ARMED,
    MODE_DISARMED
}

enum class AlarmTone(val displayName: String) {
    SIREN_EMERGENCY("Emergency Patrol Siren"),
    SIREN_PULSE("Rapid Pulse Klaxon"),
    SIREN_HIGH_PITCH("High-Decibel Piercing Tone"),
    SYSTEM_ALARM("Device Default Alarm")
}

@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: SecurityEventType,
    val mode: SecurityMode? = null,
    val title: String,
    val details: String,
    val authMethod: String? = null,
    val authSuccess: Boolean? = null,
    val alarmStartTime: Long? = null,
    val alarmStopTime: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)

class SecurityConverters {
    @TypeConverter
    fun fromEventType(value: SecurityEventType): String = value.name

    @TypeConverter
    fun toEventType(value: String): SecurityEventType =
        runCatching { SecurityEventType.valueOf(value) }.getOrDefault(SecurityEventType.ALARM_STARTED)

    @TypeConverter
    fun fromSecurityMode(value: SecurityMode?): String? = value?.name

    @TypeConverter
    fun toSecurityMode(value: String?): SecurityMode? =
        value?.let { runCatching { SecurityMode.valueOf(it) }.getOrNull() }
}
