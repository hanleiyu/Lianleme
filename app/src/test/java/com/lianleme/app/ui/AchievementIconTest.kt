package com.lianleme.app.ui

import com.lianleme.app.domain.AchievementTrack
import com.lianleme.app.domain.ExerciseCatalog
import com.lianleme.app.domain.Unlock
import com.lianleme.app.ui.screens.icon
import com.lianleme.app.ui.screens.medalIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AchievementIconTest {
    private val trackIcons = AchievementTrack.entries.map { it.icon }

    @Test
    fun `no two tracks share an icon`() {
        assertEquals(AchievementTrack.entries.size, trackIcons.distinct().size)
    }

    @Test
    fun `the unlock medal carries the icon of its track`() {
        AchievementTrack.entries.forEach {
            assertEquals(it.icon, Celebration.Achievement(Unlock(it, 1)).medalIcon)
        }
    }

    @Test
    fun `an exercise graduation has a medal of its own`() {
        assertFalse(Celebration.Graduation(ExerciseCatalog.all.first(), 1.5).medalIcon in trackIcons)
    }
}
