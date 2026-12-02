package com.timilehinaregbesola.mathalarm.usecases

import com.timilehinaregbesola.mathalarm.data.AlarmRepository
import com.timilehinaregbesola.mathalarm.domain.model.Alarm
import com.timilehinaregbesola.mathalarm.fake.AlarmRepositoryFake
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AddAlarmTest {
    @Test
    fun `added alarm can be found by its id`() = runTest {
        val repository = AlarmRepository(AlarmRepositoryFake())
        val alarm = Alarm(alarmId = 12, title = "Morning", isOn = true, vibrate = true)

        val id = AddAlarm(repository)(alarm)

        assertEquals(alarm.alarmId, id)
        assertEquals(alarm, FindAlarm(repository)(id))
    }
}
