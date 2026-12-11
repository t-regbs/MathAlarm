package com.timilehinaregbesola.mathalarm.fake

import com.timilehinaregbesola.mathalarm.domain.model.Alarm
import com.timilehinaregbesola.mathalarm.interactors.AlarmInteractor
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

class AlarmInteractorFake : AlarmInteractor {
    private val alarmMap: MutableMap<Long, MutableList<FakeData>> = mutableMapOf()
    
    override suspend fun schedule(alarm: Alarm, timeInMillis: Long) {
        val instant = Instant.fromEpochMilliseconds(timeInMillis)
        val dateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        
        val existingTimes = alarmMap.getOrPut(alarm.alarmId) { mutableListOf() }
        existingTimes.add(FakeData(timeInMillis, dateTime))
    }

    override suspend fun scheduleSnooze(alarm: Alarm, timeInMillis: Long) {
        cancelSnooze(alarm)
        schedule(alarm, timeInMillis)
        val times = alarmMap.getValue(alarm.alarmId)
        times[times.lastIndex] = times.last().copy(snoozed = true)
    }

    override suspend fun cancelSnooze(alarm: Alarm) {
        alarmMap[alarm.alarmId]?.removeAll { it.snoozed }
    }

    override suspend fun cancelRegularOccurrences(alarm: Alarm) {
        alarmMap[alarm.alarmId]?.removeAll { !it.snoozed }
    }

    override suspend fun cancel(alarm: Alarm) {
        alarmMap.remove(alarm.alarmId)
    }

    override suspend fun update(alarm: Alarm) {
        // For testing, update just marks all scheduled times as updated
        val existing = alarmMap[alarm.alarmId]
        if (existing != null) {
            alarmMap[alarm.alarmId] = existing.map { it.copy(updated = true) }.toMutableList()
        }
    }

    override suspend fun hasPendingOccurrence(alarm: Alarm): Boolean = isAlarmScheduled(alarm)

    fun isAlarmScheduled(alarm: Alarm): Boolean = 
        alarmMap[alarm.alarmId]?.isNotEmpty() ?: false

    fun clear() = alarmMap.clear()

    fun getAlarmTimeMillis(alarmId: Long): Long? = 
        alarmMap[alarmId]?.minByOrNull { it.timeInMillis }?.timeInMillis

    fun getScheduledAlarms(): Map<Long, List<FakeData>> = 
        alarmMap.mapValues { it.value.toList() }
}

data class FakeData(
    val timeInMillis: Long,
    val dateTime: LocalDateTime,
    val updated: Boolean = false,
    val snoozed: Boolean = false,
)
