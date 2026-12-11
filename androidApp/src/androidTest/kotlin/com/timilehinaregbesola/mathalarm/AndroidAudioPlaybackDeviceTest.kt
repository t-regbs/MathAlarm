package com.timilehinaregbesola.mathalarm

import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.timilehinaregbesola.mathalarm.interactors.AndroidAudioPlayback
import com.timilehinaregbesola.mathalarm.interactors.AudioPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.koin.core.context.GlobalContext
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Real MediaPlayer/ContentResolver verification; no UI automation or synthetic alarm delivery. */
class AndroidAudioPlaybackDeviceTest {
    @Test fun deletedPreviewToneStillProducesAnActiveAlarmTrack() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val audio = context.getSystemService(AudioManager::class.java)
        val preview = GlobalContext.get().get<AudioPlayer>()
        val tone = File.createTempFile("preview", ".mp3", context.cacheDir)
        fun playing() = audio.activePlaybackConfigurations.any {
            it.audioAttributes.usage == AudioAttributes.USAGE_ALARM
        }
        try {
            assertFalse(playing())
            context.resources.openRawResource(R.raw.alarm_fallback).use { input ->
                tone.outputStream().use { input.copyTo(it) }
            }
            instrumentation.runOnMainSync {
                preview.init()
                preview.setDataSourceFromString(Uri.fromFile(tone).toString())
            }
            check(tone.delete())
            instrumentation.runOnMainSync { preview.startAlarmAudio() }
            withTimeout(10_000) { while (!playing()) delay(100) }
        } finally {
            instrumentation.runOnMainSync { preview.stop() }
            tone.delete()
        }
        withTimeout(5_000) { while (playing()) delay(100) }
    }

    @Test fun allSourcesUnavailableReportsTerminalFailure() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val playback = AndroidAudioPlayback(instrumentation.targetContext)
        val terminal = CountDownLatch(1)
        val starts = AtomicInteger()
        val failures = AtomicInteger()
        try {
            instrumentation.runOnMainSync {
                playback.play(listOf("content://missing/first", "content://missing/second"),
                    onStarted = { starts.incrementAndGet() },
                    onSourceFailed = { failures.incrementAndGet() },
                    onFailure = { terminal.countDown() })
            }
            assertTrue(terminal.await(10, TimeUnit.SECONDS))
            assertEquals(2, failures.get())
            assertEquals(0, starts.get())
        } finally { instrumentation.runOnMainSync { playback.close() } }
    }

    @Test fun replacingAnAlreadyPlayingToneStartsTheNextRequest() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val playback = AndroidAudioPlayback(context)
        val sources = listOf("android.resource://${context.packageName}/${R.raw.alarm_fallback}")
        try {
            repeat(2) {
                val started = CountDownLatch(1)
                instrumentation.runOnMainSync {
                    playback.play(sources, onStarted = { started.countDown() })
                }
                assertTrue(started.await(10, TimeUnit.SECONDS))
            }
        } finally { instrumentation.runOnMainSync { playback.close() } }
    }

    @Test fun missingContentUriFallsBackToBundledAudio() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val playback = AndroidAudioPlayback(context)
        val started = CountDownLatch(1)
        val failures = AtomicInteger()
        val sourceFailures = AtomicInteger()
        try {
            instrumentation.runOnMainSync {
                playback.play(listOf("content://missing/reliability-tone",
                    "android.resource://${context.packageName}/${R.raw.alarm_fallback}"),
                    onStarted = { started.countDown() },
                    onSourceFailed = { sourceFailures.incrementAndGet() },
                    onFailure = { failures.incrementAndGet() })
            }
            assertTrue("Bundled fallback must reach MediaPlayer.start", started.await(10, TimeUnit.SECONDS))
            assertEquals(1, sourceFailures.get())
            assertEquals(0, failures.get())
        } finally { instrumentation.runOnMainSync { playback.close() } }
    }

    @Test fun stoppingQueuedPlaybackPreventsItsStartAndAllowsNextAlarm() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val playback = AndroidAudioPlayback(context)
        val source = "android.resource://${context.packageName}/${R.raw.alarm_fallback}"
        val cancelledStarts = AtomicInteger()
        val nextStarted = CountDownLatch(1)
        try {
            instrumentation.runOnMainSync {
                repeat(20) {
                    playback.play(listOf(source), onStarted = { cancelledStarts.incrementAndGet() })
                    playback.stop()
                }
                playback.play(listOf(source), onStarted = { nextStarted.countDown() })
            }
            assertTrue("Next alarm must play after cancellation", nextStarted.await(10, TimeUnit.SECONDS))
            assertEquals(0, cancelledStarts.get())
        } finally { instrumentation.runOnMainSync { playback.close() } }
    }
}
