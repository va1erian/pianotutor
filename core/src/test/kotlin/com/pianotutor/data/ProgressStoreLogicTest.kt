package com.pianotutor.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressStoreLogicTest {
    private val track = listOf("a", "b", "c")

    @Test fun firstLessonAlwaysUnlocked() {
        assertTrue(ProgressStore.isUnlockedIn(track, "a", emptyMap()))
    }

    @Test fun nextLessonNeedsAStarOnThePrevious() {
        assertFalse(ProgressStore.isUnlockedIn(track, "b", emptyMap()))
        assertFalse(ProgressStore.isUnlockedIn(track, "b", mapOf("a" to LessonProgress(stars = 0, passedFreePlay = true))))
        assertTrue(ProgressStore.isUnlockedIn(track, "b", mapOf("a" to LessonProgress(stars = 1))))
        assertFalse(ProgressStore.isUnlockedIn(track, "c", mapOf("a" to LessonProgress(stars = 3))))
    }

    @Test fun unknownLessonIsLocked() {
        assertFalse(ProgressStore.isUnlockedIn(track, "zzz", emptyMap()))
    }

    @Test fun firstPracticeStartsStreakAtOne() {
        val s = ProgressStore.registerPracticeDay(PracticeStats(), 100)
        assertEquals(1, s.streakDays)
        assertEquals(100L, s.lastPracticeDay)
    }

    @Test fun sameDayDoesNotChangeStreak() {
        val s = PracticeStats(streakDays = 3, lastPracticeDay = 100)
        assertEquals(s, ProgressStore.registerPracticeDay(s, 100))
    }

    @Test fun consecutiveDayExtendsStreak() {
        val s = ProgressStore.registerPracticeDay(PracticeStats(streakDays = 3, lastPracticeDay = 100), 101)
        assertEquals(4, s.streakDays)
        assertEquals(101L, s.lastPracticeDay)
    }

    @Test fun gapResetsStreak() {
        val s = ProgressStore.registerPracticeDay(PracticeStats(streakDays = 9, lastPracticeDay = 100), 103)
        assertEquals(1, s.streakDays)
    }

    @Test fun effectiveStreakExpires() {
        val s = PracticeStats(streakDays = 5, lastPracticeDay = 100)
        assertEquals(5, ProgressStore.effectiveStreak(s, 100))
        assertEquals(5, ProgressStore.effectiveStreak(s, 101))
        assertEquals(0, ProgressStore.effectiveStreak(s, 102))
    }
}
