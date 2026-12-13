package com.pianotutor.engine

import com.pianotutor.music.ChordShape
import com.pianotutor.music.ChordStep
import com.pianotutor.music.NoteNaming
import com.pianotutor.music.Notes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordSessionTest {
    @After fun resetNaming() { Notes.naming = NoteNaming.LETTERS }

    private val c = ChordShape("C", listOf(60, 64, 67), fingers = listOf(1, 3, 5))
    private val f = ChordShape("F", listOf(60, 65, 69), fingers = listOf(1, 2, 5))
    private val steps = listOf(ChordStep(c, 0.0, 4.0), ChordStep(f, 4.0, 4.0))

    private fun freePlay(): Harness {
        val h = harnessFor(chordLesson(steps))
        h.session.start(); h.session.next()
        return h
    }

    @Test fun listenPlaysAllChordNotesTogether() {
        val h = harnessFor(chordLesson(steps))
        h.session.start()
        h.advanceMs(100)
        assertEquals(listOf("on:60", "on:64", "on:67"), h.synth.calls.filter { it.startsWith("on:") })
        assertEquals(setOf(60, 64, 67), h.st.expectedNow)
        h.advanceMs(4200) // 8 beats = 4000 ms
        assertEquals(Phase.FREE_PLAY, h.st.phase)
        assertEquals(6, h.synth.calls.count { it.startsWith("on:") })
    }

    @Test fun chordCompletesWhenAllNotesHeldInAnyOrder() {
        val h = freePlay()
        assertEquals("C", h.st.message)
        assertEquals(setOf(60, 64, 67), h.st.expectedNow)
        h.press(67); h.press(60)
        assertEquals(TargetStatus.ACTIVE, h.st.targets[0])
        h.press(64)
        assertEquals(TargetStatus.HIT, h.st.targets[0])
        assertEquals(setOf(60, 65, 69), h.st.expectedNow)
        assertEquals("F", h.st.message)
    }

    @Test fun tappingNotesOneByOneDoesNotCompleteChord() {
        val h = freePlay()
        h.tap(60); h.tap(64); h.tap(67)
        assertEquals(TargetStatus.ACTIVE, h.st.targets[0])
    }

    @Test fun extraNoteIsFlaggedAsWrong() {
        val h = freePlay()
        h.press(60)
        h.press(62)
        assertEquals(setOf(62), h.st.wrongNotes)
        assertEquals(0, h.st.streak)
        assertTrue(h.st.message, h.st.message.startsWith("Expected"))
        h.press(62) // second mistake: stronger hint
        assertTrue(h.st.message, h.st.message.startsWith("Hint: hold"))
    }

    @Test fun solfegeChordNameAndMessages() {
        Notes.naming = NoteNaming.SOLFEGE
        val h = freePlay()
        assertEquals("Do", h.st.message)
        h.press(61)
        assertEquals("Expected Do + Mi + Sol, you played Do#", h.st.message)
    }

    @Test fun passingFreePlayAndFullLadder() {
        val h = freePlay()
        for (s in steps) { s.chord.notes.forEach { h.press(it) }; s.chord.notes.forEach { h.release(it) } }
        assertTrue(h.st.passedPhase)
        h.session.next()
        assertEquals(Phase.TEMPO, h.st.phase)
        for (expected in listOf(50, 70, 85, 100)) {
            assertEquals(expected, h.st.tempoPercent)
            for (s in steps) {
                h.runToBeat(s.startBeat)
                s.chord.notes.forEach { h.press(it) }
                s.chord.notes.forEach { h.release(it) }
            }
            h.advanceMs(20000)
            assertTrue(h.st.passedPhase)
            if (expected != 100) h.session.next()
        }
        assertEquals(Phase.RESULT, h.st.phase)
        assertEquals(3, h.st.stars)
    }

    @Test fun partialChordInTempoIsNotWrongButMissedWhenIncomplete() {
        val h = freePlay()
        for (s in steps) { s.chord.notes.forEach { h.press(it) }; s.chord.notes.forEach { h.release(it) } }
        h.session.next()
        h.runToBeat(0.0)
        h.press(60); h.release(60) // only one note of the chord
        assertTrue(h.st.wrongNotes.isEmpty())
        h.advanceMs(30000)
        assertEquals(TargetStatus.MISSED, h.st.targets[0])
        assertFalse(h.st.passedPhase)
    }

    @Test fun lateChordGetsHalfCredit() {
        val h = freePlay()
        for (s in steps) { s.chord.notes.forEach { h.press(it) }; s.chord.notes.forEach { h.release(it) } }
        h.session.next()
        h.runToBeat(0.0)
        h.runToBeat(0.5) // 0.5 beat late, window 0.35
        c.notes.forEach { h.press(it) }
        assertEquals(TargetStatus.EARLY_OR_LATE, h.st.targets[0])
        assertEquals("Late", h.st.message)
    }
}
