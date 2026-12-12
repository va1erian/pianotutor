package com.pianotutor.engine

import com.pianotutor.music.Notes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import kotlin.random.Random
import org.junit.Test

class NoteDrillTest {
    /** Always returns the lowest value, so the first candidate is always chosen. */
    private object FirstRandom : Random() {
        override fun nextBits(bitCount: Int): Int = 0
    }

    @Test fun levelOnePoolIsFiveWhiteKeysFromMiddleC() {
        assertEquals(listOf(60, 62, 64, 65, 67), NoteDrill.poolFor(1))
    }

    @Test fun poolsGrowAndOnlyLevelFiveHasBlackKeys() {
        for (level in 1..4) assertTrue("level $level", NoteDrill.poolFor(level).none { Notes.isBlack(it) })
        assertTrue(NoteDrill.poolFor(5).any { Notes.isBlack(it) })
        assertTrue(NoteDrill.includesSharps(5))
        assertFalse(NoteDrill.includesSharps(4))
        assertTrue(NoteDrill.poolFor(4).size > NoteDrill.poolFor(2).size)
    }

    @Test fun bassLevelStaysBelowMiddleC() {
        assertTrue(NoteDrill.poolFor(3).all { it < 60 })
    }

    @Test fun trebleLevelStaysOnTheStaff() {
        assertTrue(NoteDrill.poolFor(2).all { it in 64..77 })
    }

    @Test fun neverRepeatsTheSameNoteTwiceInARow() {
        val drill = NoteDrill(2, random = Random(7))
        var prev = drill.current
        repeat(200) {
            drill.submitKey(drill.current)
            assertTrue(drill.current != prev)
            assertTrue(drill.current in NoteDrill.poolFor(2))
            prev = drill.current
        }
    }

    @Test fun deterministicWithInjectedRandom() {
        val a = NoteDrill(1, random = Random(42))
        val b = NoteDrill(1, random = Random(42))
        repeat(20) {
            assertEquals(a.current, b.current)
            a.submitKey(a.current); b.submitKey(b.current)
        }
    }

    @Test fun constantRandomPicksFirstOtherNote() {
        val drill = NoteDrill(1, random = FirstRandom)
        assertEquals(60, drill.current)
        drill.submitKey(60)
        assertEquals(62, drill.current)
    }

    @Test fun singleNotePoolDoesNotLoop() {
        val drill = NoteDrill(1, pool = listOf(60), random = FirstRandom)
        assertEquals(60, drill.current)
        assertTrue(drill.submitKey(60).correct)
        assertEquals(60, drill.current)
    }

    @Test fun keyAnswerIsOctaveExact() {
        val drill = NoteDrill(1, pool = listOf(60), random = FirstRandom)
        assertFalse(drill.submitKey(72).correct)
        assertFalse(drill.submitKey(48).correct)
        assertTrue(drill.submitKey(60).correct)
    }

    @Test fun nameAnswerIgnoresOctave() {
        val drill = NoteDrill(1, pool = listOf(64), random = FirstRandom)
        assertFalse(drill.submitPitchClass(5).correct)
        assertTrue(drill.submitPitchClass(4 + 12).correct) // normalised modulo 12
    }

    @Test fun answerReportsExpectedAndPlayed() {
        val drill = NoteDrill(1, pool = listOf(64), random = FirstRandom)
        val a = drill.submitKey(65)
        assertEquals(64, a.expected)
        assertEquals(65, a.played)
        assertFalse(a.correct)
    }

    @Test fun cleanAnswersBuildStreakAndAccuracy() {
        val drill = NoteDrill(1, random = FirstRandom)
        repeat(3) { drill.submitKey(drill.current) }
        val s = drill.state
        assertEquals(3, s.answered)
        assertEquals(3, s.firstTry)
        assertEquals(3, s.streak)
        assertEquals(3, s.bestStreak)
        assertEquals(100, s.accuracyPercent)
    }

    @Test fun mistakeBreaksStreakKeepsNoteAndLowersAccuracy() {
        val drill = NoteDrill(1, random = FirstRandom)
        drill.submitKey(drill.current)                 // clean
        val note = drill.current
        drill.submitKey(note + 1)                      // wrong, note stays
        assertEquals(note, drill.current)
        assertEquals(1, drill.state.mistakes)
        assertEquals(0, drill.state.streak)
        assertTrue(drill.state.currentMissed)
        drill.submitKey(note)                          // right after a mistake: finished, not first try
        val s = drill.state
        assertEquals(2, s.answered)
        assertEquals(1, s.firstTry)
        assertEquals(0, s.streak)
        assertEquals(1, s.bestStreak)
        assertEquals(50, s.accuracyPercent)
        assertFalse(s.currentMissed)
    }

    @Test fun repeatedWrongAnswersCountEach() {
        val drill = NoteDrill(1, pool = listOf(60, 62), random = FirstRandom)
        drill.submitKey(61); drill.submitKey(61)
        assertEquals(2, drill.state.mistakes)
        assertEquals(0, drill.state.answered)
    }

    @Test fun skipCountsAsMistakeAndAdvances() {
        val drill = NoteDrill(1, random = FirstRandom)
        val first = drill.current
        drill.skip()
        assertTrue(drill.current != first)
        assertEquals(1, drill.state.answered)
        assertEquals(1, drill.state.mistakes)
        assertEquals(0, drill.state.accuracyPercent)
    }

    @Test fun skipAfterMistakeDoesNotDoubleCount() {
        val drill = NoteDrill(1, random = FirstRandom)
        drill.submitKey(drill.current + 1)
        drill.skip()
        assertEquals(1, drill.state.mistakes)
    }

    @Test fun accuracyOfFreshDrillIsZero() {
        assertEquals(0, NoteDrill(3).state.accuracyPercent)
    }

    @Test fun levelIsClamped() {
        assertEquals(NoteDrill.poolFor(1), NoteDrill.poolFor(-3))
        assertEquals(NoteDrill.poolFor(5), NoteDrill.poolFor(99))
    }

    @Test fun descriptionsContainNoLetterNames() {
        for (level in 1..NoteDrill.LEVEL_COUNT) {
            val words = NoteDrill.describe(level).split(" ", ",", "(", ")")
            assertTrue(words.none { it.length == 1 && it[0] in 'A'..'G' })
        }
    }
}
