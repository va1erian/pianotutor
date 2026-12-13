package com.pianotutor.content

import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.NoteNaming
import com.pianotutor.music.Notes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CurriculumTest {
    private val lessons = Curriculum.allLessons

    @After fun resetNaming() { Notes.naming = NoteNaming.LETTERS }

    @Test fun stageCounts() {
        assertTrue(Curriculum.melodyStages.size >= 10)
        assertTrue(Curriculum.chordStages.size >= 8)
        for (st in Curriculum.melodyStages) { assertEquals(LessonKind.MELODY, st.kind); assertTrue(st.lessons.size in 3..4) }
        for (st in Curriculum.chordStages) { assertEquals(LessonKind.CHORD, st.kind); assertTrue(st.lessons.size in 3..4) }
        assertEquals((1..Curriculum.melodyStages.size).toList(), Curriculum.melodyStages.map { it.number })
        assertEquals((1..Curriculum.chordStages.size).toList(), Curriculum.chordStages.map { it.number })
    }

    @Test fun gameMusicRootsStage() {
        val st = Curriculum.melodyStages.first { it.title == "Game Music Roots" }
        assertEquals(11, st.number)
        assertEquals(listOf("m-11-01", "m-11-02", "m-11-03", "m-11-04"), st.lessons.map { it.id })
        for (l in st.lessons) {
            assertTrue(l.id, l.melody!!.notes.size in 12..40)
            assertTrue(l.id, l.melody!!.notes.all { it.hand == Hand.RIGHT })
        }
    }

    @Test fun idsUniqueAndStable() {
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
        val re = Regex("^[mc]-\\d\\d-\\d\\d$")
        for (l in lessons) {
            assertTrue(l.id, re.matches(l.id))
            assertEquals(l.id.startsWith("m-"), l.kind == LessonKind.MELODY)
            assertEquals(l.id, l.melody?.id ?: l.chords!!.id)
        }
        // id encodes stage and position
        for (st in Curriculum.melodyStages + Curriculum.chordStages) st.lessons.forEachIndexed { i, l ->
            assertEquals("%s-%02d-%02d".format(if (st.kind == LessonKind.MELODY) "m" else "c", st.number, i + 1), l.id)
        }
    }

    @Test fun lessonTextPresent() {
        for (l in lessons) {
            assertTrue(l.id, l.title.isNotBlank() && l.goal.isNotBlank() && l.handPositionHint.isNotBlank())
            assertTrue(l.id, l.tips.size in 2..3)
            assertTrue(l.id, l.tips.all { it.isNotBlank() })
        }
    }

    @Test fun melodyNotesValid() {
        for (l in lessons.filter { it.kind == LessonKind.MELODY }) {
            val m = l.melody!!
            assertTrue(l.id, m.notes.isNotEmpty())
            assertEquals(l.id, m.notes.sortedBy { it.startBeat }.map { it.startBeat }, m.notes.map { it.startBeat })
            for (n in m.notes) {
                assertTrue("${l.id} midi ${n.midi}", n.midi in 36..96)
                assertTrue("${l.id} dur", n.durationBeats > 0.0)
                assertNotNull("${l.id} finger", n.finger)
                assertTrue("${l.id} finger ${n.finger}", n.finger!! in 1..5)
                assertTrue(l.id, n.startBeat >= 0.0)
            }
            // a hand never plays two notes at the same time
            for (h in Hand.values()) {
                val hn = m.notes.filter { it.hand == h }
                for (i in 1 until hn.size) assertTrue("${l.id} overlap", hn[i].startBeat >= hn[i - 1].startBeat + hn[i - 1].durationBeats - 1e-9)
            }
            assertTrue(l.id, m.bpm in 40..130)
        }
    }

    @Test fun handsAreSensible() {
        for (l in lessons) {
            val rh = handNotes(l, Hand.RIGHT)
            val lh = handNotes(l, Hand.LEFT)
            if (rh.isNotEmpty()) assertTrue("${l.id} RH too low", rh.average() >= 52)
            if (lh.isNotEmpty()) assertTrue("${l.id} LH too high", lh.average() <= 62)
            if (rh.isNotEmpty() && lh.isNotEmpty()) assertTrue(l.id, rh.average() > lh.average())
            if (rh.isNotEmpty()) assertTrue("${l.id} RH uses left hand range", rh.min() >= 52)
            if (lh.isNotEmpty()) assertTrue("${l.id} LH range", lh.max() <= 72)
        }
    }

    @Test fun fingeringIsPlausible() {
        // Within one hand, consecutive notes that are in the same position never use the same finger on different keys
        // unless the leap is a half step or less (hand shifts are explicit in the data).
        for (l in lessons.filter { it.kind == LessonKind.MELODY }) for (h in Hand.values()) {
            val hn = l.melody!!.notes.filter { it.hand == h }
            for (i in 1 until hn.size) {
                val a = hn[i - 1]; val b = hn[i]
                if (a.finger == b.finger && a.midi != b.midi) {
                    // allowed only for explicit hand-shift cases: at most a whole step (documented in the lesson tips)
                    assertTrue("${l.id} same finger ${a.finger} for ${a.midi}->${b.midi}", kotlin.math.abs(a.midi - b.midi) <= 2 && l.id in setOf("m-05-04"))
                }
                // finger order matches pitch direction within a five-finger span
                val span = kotlin.math.abs(a.midi - b.midi)
                if (span in 1..4 && a.finger != null && b.finger != null && a.finger != b.finger && l.id !in setOf("m-10-01", "m-10-02", "m-10-03", "m-10-04", "m-06-04", "m-05-04", "m-11-03")) {
                    val up = b.midi > a.midi
                    val rising = if (h == Hand.RIGHT) b.finger!! > a.finger!! else b.finger!! < a.finger!!
                    assertTrue("${l.id} finger direction ${a.midi}->${b.midi}", rising == up)
                }
            }
        }
    }

    @Test fun chordsValid() {
        val nameRe = Regex("^[A-G][#b]?(m|maj|dim|aug)?\\d*(/[A-G][#b]?)?$")
        for (l in lessons.filter { it.kind == LessonKind.CHORD }) {
            val c = l.chords!!
            assertTrue(l.id, c.steps.isNotEmpty())
            assertEquals(l.id, c.steps.sortedBy { it.startBeat }.map { it.startBeat }, c.steps.map { it.startBeat })
            for (i in c.steps.indices) {
                val s = c.steps[i]
                assertTrue("${l.id} dur", s.durationBeats > 0.0)
                if (i > 0) assertTrue("${l.id} steps overlap", s.startBeat >= c.steps[i - 1].startBeat + c.steps[i - 1].durationBeats - 1e-9)
                val ch = s.chord
                assertTrue("${l.id} ${ch.name}", nameRe.matches(ch.name))
                assertEquals("${l.id} ${ch.name} fingers", ch.notes.size, ch.fingers.size)
                assertEquals(ch.notes.sorted(), ch.notes)
                assertEquals(ch.notes.distinct(), ch.notes)
                assertTrue(ch.fingers.all { it in 1..5 })
                assertEquals(ch.fingers.distinct(), ch.fingers)
                assertTrue("${l.id} midi", ch.notes.all { it in 36..96 })
                assertTrue("${l.id} span", ch.notes.max() - ch.notes.min() <= 12)
                // finger numbers rise with pitch in the right hand and fall in the left hand
                if (ch.fingers.size > 1) assertEquals(
                    "${l.id} ${ch.name}", if (ch.hand == Hand.RIGHT) ch.fingers.sorted() else ch.fingers.sortedDescending(), ch.fingers)
            }
        }
    }

    @Test fun chordLessonsUseBothHandsInStage8() {
        val stage8 = Curriculum.chordStages[7]
        for (l in stage8.lessons) {
            val hands = l.chords!!.steps.map { it.chord.hand }.toSet()
            assertEquals(l.id, setOf(Hand.LEFT, Hand.RIGHT), hands)
        }
    }

    @Test fun difficultyRoughlyIncreases() {
        for (stages in listOf(Curriculum.melodyStages, Curriculum.chordStages)) {
            val avgBpm = stages.map { st -> st.lessons.map { it.bpm }.average() }
            for (i in 1 until avgBpm.size) assertTrue("bpm jump at stage ${i + 1}", kotlin.math.abs(avgBpm[i] - avgBpm[i - 1]) <= 25)
            assertTrue("early stages are slow", avgBpm.first() <= 65)
            assertTrue("late stages not slower than early", avgBpm.takeLast(3).average() >= avgBpm.take(3).average() - 1)
            val len = stages.map { st -> st.lessons.map { it.totalBeats }.average() }
            assertTrue("later stages longer", len.takeLast(3).average() > len.take(3).average())
        }
        val firstThree = Curriculum.melodyStages.first().lessons.map { it.allMidi.distinct().size }
        assertTrue(firstThree.all { it <= 3 })
        assertTrue(Curriculum.melodyStages[0].lessons.all { it.bpm in 50..60 })
    }

    @Test fun lookupsAndNextLesson() {
        for (l in lessons) {
            assertEquals(l, Curriculum.lessonById(l.id))
            assertTrue(Curriculum.stageOf(l.id)!!.lessons.contains(l))
        }
        assertNull(Curriculum.lessonById("nope"))
        assertNull(Curriculum.stageOf("nope"))
        assertNull(Curriculum.nextLesson("nope"))
        // walks the entire melody track and never leaves it
        var cur: Lesson? = Curriculum.melodyStages.first().lessons.first()
        var count = 0
        while (cur != null) { assertEquals(LessonKind.MELODY, cur.kind); count++; cur = Curriculum.nextLesson(cur.id) }
        assertEquals(Curriculum.melodyStages.sumOf { it.lessons.size }, count)
        cur = Curriculum.chordStages.first().lessons.first(); count = 0
        while (cur != null) { assertEquals(LessonKind.CHORD, cur.kind); count++; cur = Curriculum.nextLesson(cur.id) }
        assertEquals(Curriculum.chordStages.sumOf { it.lessons.size }, count)
        assertNull(Curriculum.nextLesson(Curriculum.melodyStages.last().lessons.last().id))
        assertNull(Curriculum.nextLesson(Curriculum.chordStages.last().lessons.last().id))
        assertEquals("m-01-02", Curriculum.nextLesson("m-01-01")!!.id)
        assertEquals("m-02-01", Curriculum.nextLesson(Curriculum.melodyStages[0].lessons.last().id)!!.id)
    }

    @Test fun renderBothNamings() {
        assertEquals("Put your thumb on C4", LessonText.render("Put your thumb on {C4}", NoteNaming.LETTERS))
        assertEquals("Put your thumb on Do4", LessonText.render("Put your thumb on {C4}", NoteNaming.SOLFEGE))
        assertEquals("F#4", LessonText.render("{F#4}", NoteNaming.LETTERS))
        assertEquals("Fa#4", LessonText.render("{F#4}", NoteNaming.SOLFEGE))
        assertEquals("Bb3", LessonText.render("{Bb3}", NoteNaming.LETTERS))
        assertEquals("Sib3", LessonText.render("{Bb3}", NoteNaming.SOLFEGE))
        assertEquals("C and G#", LessonText.render("{C} and {G#}", NoteNaming.LETTERS))
        assertEquals("Do and Sol#", LessonText.render("{C} and {G#}", NoteNaming.SOLFEGE))
        assertEquals("Am G/B G7", LessonText.render("{chord:Am} {chord:G/B} {chord:G7}", NoteNaming.LETTERS))
        assertEquals("Lam Sol/Si Sol7", LessonText.render("{chord:Am} {chord:G/B} {chord:G7}", NoteNaming.SOLFEGE))
        assertEquals("plain text", LessonText.render("plain text", NoteNaming.SOLFEGE))
        assertEquals("{X1} stays", LessonText.render("{X1} stays", NoteNaming.LETTERS))
        // default naming follows Notes.naming
        Notes.naming = NoteNaming.SOLFEGE
        assertEquals("Ré4", LessonText.render("{D4}"))
        Notes.naming = NoteNaming.LETTERS
        assertEquals("D4", LessonText.render("{D4}"))
    }

    private fun handNotes(l: Lesson, h: Hand): List<Int> =
        l.melody?.notes?.filter { it.hand == h }?.map { it.midi }
            ?: l.chords!!.steps.filter { it.chord.hand == h }.flatMap { it.chord.notes }

    private fun allTexts(): List<String> {
        val out = ArrayList<String>()
        for (st in Curriculum.melodyStages + Curriculum.chordStages) { out += st.title; out += st.description }
        for (l in lessons) {
            out += l.title; out += l.goal; out += l.handPositionHint; out += l.tips
            l.melody?.let { out += it.title; out += it.keyName }
            l.chords?.let { out += it.title }
        }
        for (s in Orientation.steps) { out += s.title; out += s.text }
        return out
    }

    @Test fun allTokensRenderWithoutLeftovers() {
        for (naming in NoteNaming.values()) for (t in allTexts()) {
            val r = LessonText.render(t, naming)
            assertFalse("leftover braces in '$t' -> '$r'", r.contains('{') || r.contains('}'))
        }
    }

    @Test fun noHardcodedNoteLettersInSolfege() {
        // In solfege mode no standalone note letter (C, D#, Bb, Am7, G/B ...) may survive.
        val letter = Regex("(?<![A-Za-z])[A-G][#b]?(m|maj|dim)?\\d?(?![A-Za-z])")
        for (t in allTexts()) {
            val r = LessonText.render(t, NoteNaming.SOLFEGE)
            assertFalse("hardcoded letter in '$t' -> '$r'", letter.containsMatchIn(r))
        }
    }

    @Test fun tokensRenderDifferentlyInSolfege() {
        val l = Curriculum.lessonById("m-01-01")!!
        val a = LessonText.render(l.handPositionHint, NoteNaming.LETTERS)
        val b = LessonText.render(l.handPositionHint, NoteNaming.SOLFEGE)
        assertTrue(a.contains("C4") && b.contains("Do4"))
    }

    @Test fun orientationSteps() {
        assertTrue(Orientation.steps.size >= 8)
        for (s in Orientation.steps) {
            assertTrue(s.title.isNotBlank() && s.text.isNotBlank())
            assertTrue(s.highlightMidi.all { it in 36..96 })
            s.prompt?.let { p -> assertTrue(p.isNotEmpty() && p.all { it in 36..96 }) }
        }
        assertTrue(Orientation.steps.any { it.prompt == setOf(60) })
        assertTrue(Orientation.steps.any { it.prompt == null })
    }
}
