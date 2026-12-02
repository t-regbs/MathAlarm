package com.timilehinaregbesola.mathalarm.presentation.appsettings

import com.russhwolf.settings.MapSettings
import io.kotest.matchers.shouldBe
import kotlin.test.Test

class AlarmPreferencesMigrationTest {
    @Test
    fun `legacy migration marks only the recorded feature and persists the result`() {
        for (legacyId in listOf("math-challenges-v1", "skip-next-alarm-v1")) {
            val settings = MapSettings().apply { putString("mathalarm_last_announcement", legacyId) }
            val preferences = AlarmPreferencesImpl(settings)
            preferences.seenAnnouncementIds.value shouldBe setOf(legacyId)
            settings.hasKey("mathalarm_last_announcement") shouldBe false

            val recreated = AlarmPreferencesImpl(settings)
            recreated.seenAnnouncementIds.value shouldBe setOf(legacyId)
        }
    }

    @Test
    fun `migration preserves features already stored by the new system`() {
        val settings = MapSettings().apply {
            putBoolean("mathalarm_seen_announcement_math-challenges-v1", true)
            putString("mathalarm_last_announcement", "skip-next-alarm-v1")
        }
        val preferences = AlarmPreferencesImpl(settings)
        preferences.hasSeenAnnouncement("math-challenges-v1") shouldBe true
        preferences.hasSeenAnnouncement("skip-next-alarm-v1") shouldBe true
    }

}
