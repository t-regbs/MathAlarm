package com.timilehinaregbesola.mathalarm.interactors

import co.touchlab.kermit.Logger
import com.timilehinaregbesola.mathalarm.domain.model.Alarm
import com.timilehinaregbesola.mathalarm.notification.AlarmNotificationScheduler

class AlarmInteractorImpl(
    private val alarmManager: AlarmNotificationScheduler,
    private val logger: Logger
) : AlarmInteractor {

    override suspend fun schedule(alarm: Alarm, timeInMillis: Long) = alarmManager.onIo {
        logger.d("AlarmInteractorImpl.schedule: alarmId=${alarm.alarmId}, timeInMillis=$timeInMillis")
        scheduleAlarm(alarm, timeInMillis)
    }

    override suspend fun scheduleSnooze(alarm: Alarm, timeInMillis: Long) = alarmManager.onIo {
        scheduleSnooze(alarm, timeInMillis)
    }

    override suspend fun cancelRegularOccurrences(alarm: Alarm) =
        alarmManager.onIo { cancelRegularOccurrences(alarm) }

    override suspend fun cancelSnooze(alarm: Alarm) =
        alarmManager.onIo { cancelSnooze(alarm) }

    override suspend fun cancel(alarm: Alarm) = alarmManager.onIo {
        logger.d("AlarmInteractorImpl.cancel: alarmId=${alarm.alarmId}")
        cancelAlarm(alarm)
    }

    override suspend fun update(alarm: Alarm) {
        logger.d("AlarmInteractorImpl.update: alarmId=${alarm.alarmId}")
        alarmManager.updateAlarm(alarm)
    }

    override suspend fun hasPendingOccurrence(alarm: Alarm): Boolean {
        logger.d("AlarmInteractorImpl.hasPendingOccurrence: alarmId=${alarm.alarmId}")
        return alarmManager.hasPendingOccurrence(alarm)
    }
}
