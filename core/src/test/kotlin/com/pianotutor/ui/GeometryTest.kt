package com.pianotutor.ui

import com.pianotutor.engine.SessionState
import com.pianotutor.music.ChordExercise
import com.pianotutor.music.ChordShape
import com.pianotutor.music.ChordStep
import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Melody
import com.pianotutor.music.NoteEvent
import com.pianotutor.music.Notes
import com.pianotutor.ui.components.KeyLayout
import com.pianotutor.ui.components.StaffLayout
import com.pianotutor.ui.components.fingerHintsFor
import com.pianotutor.ui.components.keyboardRangeFor
import com.pianotutor.ui.components.ledgerLineSteps
import com.pianotutor.ui.components.noteShapeFor
import com.pianotutor.ui.components.staffLayoutFor
import com.pianotutor.ui.components.staffStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryTest {
    private fun melodyLesson(vararg midis: Int, hand: Hand = Hand.RIGHT): Lesson = Lesson(
        id = "t", kind = LessonKind.MELODY, title = "t", goal = "g", tips = emptyList(), handPositionHint = "h",
        melody = Melody("m", "m", 100, notes = midis.mapIndexed { i, m -> NoteEvent(m, i.toDouble(), 1.0, hand, i % 5 + 1) }),
    )

    @Test fun staffSteps() {
        assertEquals(0, staffStep(60))
        assertEquals(0, staffStep(61)) // C# sits on the C line/space
        assertEquals(1, staffStep(62))
        assertEquals(2, staffStep(64))  // E4 bottom treble line
        assertEquals(10, staffStep(77)) // F5 top treble line
        assertEquals(-2, staffStep(57)) // A3 top bass line
        assertEquals(-10, staffStep(43)) // G2 bottom bass line
        assertEquals(7, staffStep(72))
    }

    @Test fun ledgerLines() {
        assertEquals(listOf(0), ledgerLineSteps(0, 2, 10))
        assertEquals(emptyList<Int>(), ledgerLineSteps(1, 2, 10))
        assertEquals(listOf(0), ledgerLineSteps(-1, 2, 10))
        assertEquals(listOf(0, -2), ledgerLineSteps(-2, 2, 10))
        assertEquals(listOf(12), ledgerLineSteps(12, 2, 10))
        assertEquals(emptyList<Int>(), ledgerLineSteps(11, 2, 10))
        assertEquals(emptyList<Int>(), ledgerLineSteps(6, 2, 10))
        assertEquals(listOf(0), ledgerLineSteps(0, -10, -2).filter { it == 0 })
    }

    @Test fun noteShapes() {
        assertTrue(noteShapeFor(4.0).open && !noteShapeFor(4.0).stem)
        assertTrue(noteShapeFor(2.0).open && noteShapeFor(2.0).stem)
        assertFalse(noteShapeFor(1.0).open)
        assertEquals(1, noteShapeFor(0.5).flags)
        assertEquals(2, noteShapeFor(0.25).flags)
        assertEquals(1, noteShapeFor(1.5).dots)
        assertEquals(1, noteShapeFor(3.0).dots)
        assertEquals(0, noteShapeFor(2.0).dots)
        assertEquals(1, noteShapeFor(0.75).dots)
    }

    @Test fun staffLayoutChoice() {
        assertEquals(StaffLayout.TREBLE, staffLayoutFor(melodyLesson(60, 62, 64)))
        assertEquals(StaffLayout.BASS, staffLayoutFor(melodyLesson(48, 50, 52)))
        assertEquals(StaffLayout.GRAND, staffLayoutFor(melodyLesson(48, 72)))
    }

    @Test fun keyLayoutAlignment() {
        val l = KeyLayout(60, 72, 700f) // C4..C5 = 8 white keys
        assertEquals(8, l.whiteCount)
        assertEquals(87.5f, l.whiteWidth, 0.001f)
        assertEquals(0f, l.left(60), 0.001f)
        assertEquals(87.5f * 7, l.left(72), 0.001f)
        // C# is centred on the boundary of C and D
        assertEquals(87.5f, l.centerX(61), 0.001f)
        assertEquals(l.whiteWidth * 0.62f, l.width(61), 0.001f)
        // black key range snaps to white keys
        val b = KeyLayout(61, 70, 700f)
        assertEquals(60, b.low)
        assertEquals(71, b.high)
    }

    @Test fun hitTestPrefersBlackKeys() {
        val l = KeyLayout(60, 72, 800f) // white width 100
        val h = 200f
        assertEquals(60, l.midiAt(10f, 190f, h))
        assertEquals(61, l.midiAt(100f, 20f, h))   // on the C#/D boundary, near the top
        assertEquals(60, l.midiAt(80f, 190f, h))   // lower half: white key even near the boundary
        assertEquals(62, l.midiAt(150f, 20f, h))   // D, between the two black keys
        assertEquals(72, l.midiAt(799f, 150f, h))
        assertNull(l.midiAt(-1f, 10f, h))
        assertNull(l.midiAt(10f, 300f, h))
    }

    @Test fun keyboardRangeBounds() {
        val lesson = melodyLesson(60, 62, 64)
        for (w in listOf(700f, 900f, 1100f, 1400f)) {
            val (lo, hi) = keyboardRangeFor(lesson, w)
            assertFalse(Notes.isBlack(lo))
            assertFalse(Notes.isBlack(hi))
            assertTrue(lo <= 59 && hi >= 65)
            val whites = KeyLayout(lo, hi, w).whiteCount
            assertTrue("whites=$whites", whites >= 14 && whites <= 36)
            assertTrue("key width", w / whites >= 43.9f || whites == 14)
        }
        // wide lesson: all notes included
        val wide = melodyLesson(40, 88)
        val (lo, hi) = keyboardRangeFor(wide, 1000f)
        assertTrue(lo <= 40 && hi >= 88)
    }

    @Test fun keyboardRangeIncludesBlackLessonNotes() {
        val (lo, hi) = keyboardRangeFor(melodyLesson(61, 70), 1000f)
        assertTrue(lo < 61 && hi > 70)
    }

    @Test fun fingerHintsFromMelodyAndChords() {
        val mel = melodyLesson(60, 62, 64)
        val s = SessionState(lesson = mel, currentBeat = 1.0, expectedNow = setOf(62))
        val h = fingerHintsFor(s)
        assertEquals(1, h.size)
        assertEquals(Hand.RIGHT, h[62]!!.hand)
        assertEquals(2, h[62]!!.finger)

        val chord = ChordShape("C", listOf(48, 52, 55), Hand.LEFT, listOf(5, 3, 1))
        val chordLesson = Lesson(
            "c", LessonKind.CHORD, "c", "g", emptyList(), "h",
            chords = ChordExercise("c", "c", 80, steps = listOf(ChordStep(chord, 0.0, 4.0))),
        )
        val ch = fingerHintsFor(SessionState(lesson = chordLesson, expectedNow = setOf(48, 52, 55)))
        assertEquals(5, ch[48]!!.finger)
        assertEquals(Hand.LEFT, ch[55]!!.hand)
        assertEquals(1, ch[55]!!.finger)
        assertTrue(fingerHintsFor(SessionState(lesson = chordLesson)).isEmpty())
    }
}
