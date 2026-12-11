package com.timilehinaregbesola.mathalarm

import android.os.StrictMode
import android.media.AudioAttributes
import android.media.AudioManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import com.timilehinaregbesola.mathalarm.domain.model.Alarm
import com.timilehinaregbesola.mathalarm.framework.Usecases
import com.timilehinaregbesola.mathalarm.interactors.AlarmInteractor
import com.timilehinaregbesola.mathalarm.presentation.alarmlist.AlarmListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.GlobalContext
import java.util.concurrent.CopyOnWriteArrayList

@SdkSuppress(minSdkVersion = 28)
class AlarmSchedulingThreadTest {
    @Test fun deliveryWithMissingTonePlaysWithoutMainThreadWrites() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        check(context.packageName.endsWith(".debug"))
        val audio = context.getSystemService(AudioManager::class.java)
        fun playing() = audio.activePlaybackConfigurations.any {
            it.audioAttributes.usage == AudioAttributes.USAGE_ALARM
        }
        assertFalse(playing())
        val commands = GlobalContext.get().get<Usecases>()
        val backend = GlobalContext.get().get<AlarmInteractor>()
        val trigger = System.currentTimeMillis() + 3_000
        val alarm = Alarm(alarmId = 900010L, isOn = true, isSaved = true,
            alarmTone = "content://missing/reliability-tone", scheduleInitialized = true,
            pendingTimes = listOf(trigger))
        check(commands.findAlarm(alarm.alarmId) == null)
        try {
            commands.command { addAlarm(alarm); backend.schedule(alarm, trigger) }
            checkSchedulerWrites {
                withTimeout(15_000) { while (!playing()) delay(100) }
            }
        } finally {
            commands.command { deleteAlarm(alarm.alarmId) }
            withTimeout(5_000) { while (playing()) delay(100) }
        }
    }

    private suspend fun checkSchedulerWrites(block: suspend () -> Unit) {
        val writes = CopyOnWriteArrayList<String>()
        withContext(Dispatchers.Main) {
            val previous = StrictMode.getThreadPolicy()
            try {
                StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskWrites()
                    .penaltyListener({ it.run() }) { violation ->
                        if (violation.stackTrace.any { it.className.endsWith(".AlarmNotificationScheduler") })
                            writes.add(violation.stackTraceToString())
                    }.build())
                block()
                yield()
            } finally {
                StrictMode.setThreadPolicy(previous)
            }
        }
        assertTrue(writes.firstOrNull().orEmpty(), writes.isEmpty())
    }

    @Test fun disableAndRescheduleAvoidMainThreadDiskWrites() = runBlocking {
        val commands = GlobalContext.get().get<Usecases>()
        val backend = GlobalContext.get().get<AlarmInteractor>()
        val trigger = System.currentTimeMillis() + 600_000
        val alarm = Alarm(alarmId = 900009L, isOn = true, isSaved = true,
            scheduleInitialized = true, pendingTimes = listOf(trigger))
        check(commands.findAlarm(alarm.alarmId) == null)
        try {
            commands.command { addAlarm(alarm); backend.schedule(alarm, trigger) }
            checkSchedulerWrites {
                val vm = GlobalContext.get().get<AlarmListViewModel>()
                try {
                    suspend fun toggle(enabled: Boolean) {
                        vm.setEnabled(alarm, enabled)
                        withTimeout(5_000) { vm.state.first { it.pendingOperations == 0 } }
                    }
                    toggle(false)
                    assertFalse(commands.findAlarm(alarm.alarmId)!!.isOn)
                    assertFalse(backend.hasPendingOccurrence(alarm))
                    toggle(true)
                } finally {
                    vm.close()
                }
            }
            assertTrue(commands.findAlarm(alarm.alarmId)!!.isOn)
            assertTrue(backend.hasPendingOccurrence(alarm))
        } finally {
            commands.command { deleteAlarm(alarm.alarmId) }
        }
    }
}
