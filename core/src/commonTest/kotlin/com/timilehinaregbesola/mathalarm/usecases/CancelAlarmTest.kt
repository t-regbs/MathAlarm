package com.timilehinaregbesola.mathalarm.usecases

import com.timilehinaregbesola.mathalarm.domain.model.Alarm
import com.timilehinaregbesola.mathalarm.fake.AlarmInteractorFake
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse

class CancelAlarmTest {
    @Test
    fun `cancelling removes a scheduled alarm`() = runTest {
        val backend = AlarmInteractorFake()
        val alarm = Alarm(alarmId = 11)
        backend.schedule(alarm, 1_000L)

        CancelAlarm(backend)(alarm)

        assertFalse(backend.isAlarmScheduled(alarm))
    }
}
