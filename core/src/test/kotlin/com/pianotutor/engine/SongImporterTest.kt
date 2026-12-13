package com.pianotutor.engine

import com.pianotutor.engine.midi.ImportMode
import com.pianotutor.engine.midi.ImportOptions
import com.pianotutor.engine.midi.ImportOutcome
import com.pianotutor.engine.midi.SmfFile
import com.pianotutor.engine.midi.SmfNote
import com.pianotutor.engine.midi.SmfTrack
import com.pianotutor.engine.midi.SongImporter
import com.pianotutor.music.Hand
import com.pianotutor.music.NoteEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongImporterTest {
    private val ppq = 96
    private fun n(midi: Int, startBeat: Double, durBeats: Double) =
        SmfNote(midi, (startBeat * ppq).toLong(), ((startBeat + durBeats) * ppq).toLong())

    private fun file(vararg tracks: List<SmfNote>, tempo: Double = 100.0, num: Int = 4, den: Int = 4) =
        SmfFile(1, ppq, tempo, num, den, tracks.mapIndexed { i, l -> SmfTrack(i, "Track ${i + 1}", setOf(0), l) })

    private fun run(f: SmfFile, mode: ImportMode = ImportMode.MELODY_ONLY, tracks: Set<Int> = f.tracks.map { it.index }.toSet(), name: String? = null, maxBeats: Int = 64, maxNotes: Int = 400) =
        (SongImporter.import(f, "abc", ImportOptions(tracks, mode, name, maxBeats, maxNotes), "file") as ImportOutcome.Success).song

    private fun notes(s: com.pianotutor.engine.midi.ImportedSong): List<NoteEvent> = s.lesson.melody!!.notes

    @Test fun skylineKeepsHighestAndIsMonophonic() {
        val f = file(listOf(n(60, 0.0, 2.0), n(64, 0.0, 1.0), n(67, 1.0, 1.0), n(55, 1.0, 1.0)))
        val out = notes(run(f))
        assertEquals(listOf(64, 67), out.map { it.midi })
        assertTrue(out.all { it.hand == Hand.RIGHT && it.finger == null })
    }

    @Test fun overlapsAreTrimmedInMonophonicMode() {
        val f = file(listOf(n(60, 0.0, 4.0), n(62, 1.0, 1.0)))
        val out = notes(run(f))
        assertEquals(1.0, out[0].durationBeats, 1e-9)
        assertEquals(1.0, out[1].startBeat, 1e-9)
    }

    @Test fun handSplitAtMiddleC() {
        val f = file(listOf(n(72, 0.0, 1.0), n(48, 0.0, 1.0), n(60, 1.0, 1.0), n(59, 2.0, 1.0)))
        val out = notes(run(f, ImportMode.BOTH_HANDS))
        assertEquals(Hand.LEFT, out.first { it.midi == 48 }.hand)
        assertEquals(Hand.LEFT, out.first { it.midi == 59 }.hand)
        assertEquals(Hand.RIGHT, out.first { it.midi == 60 }.hand)
        assertEquals(Hand.RIGHT, out.first { it.midi == 72 }.hand)
    }

    @Test fun polyphonyCappedAtTwoPerHand() {
        val chord = listOf(n(60, 0.0, 1.0), n(64, 0.0, 1.0), n(67, 0.0, 1.0), n(72, 0.0, 1.0))
        val low = listOf(n(36, 0.0, 1.0), n(40, 0.0, 1.0), n(43, 0.0, 1.0))
        val out = notes(run(file(chord + low), ImportMode.BOTH_HANDS))
        assertEquals(listOf(67, 72), out.filter { it.hand == Hand.RIGHT }.map { it.midi }.sorted())   // lowest dropped
        assertEquals(listOf(36, 40), out.filter { it.hand == Hand.LEFT }.map { it.midi }.sorted())    // highest dropped
    }

    @Test fun heldNotesAreShortenedWhenPolyphonyExceeded() {
        val f = file(listOf(n(72, 0.0, 4.0), n(76, 0.0, 4.0), n(79, 1.0, 1.0)))
        val out = notes(run(f, ImportMode.BOTH_HANDS))
        // At beat 1 three would sound: the lowest held note (72) is cut short.
        assertEquals(1.0, out.first { it.midi == 72 }.durationBeats, 1e-9)
        assertEquals(4.0, out.first { it.midi == 76 }.durationBeats, 1e-9)
    }

    @Test fun quantizesToSixteenthGridWithMinimumDuration() {
        val f = file(listOf(SmfNote(60, 10, 11), SmfNote(62, 100, 100 + 20)))
        val out = notes(run(f))
        // tick 10 of 96 per beat = 0.1 beat -> 0.0 (round to nearest 1/4)
        assertEquals(0.0, out[0].startBeat, 1e-9)
        assertEquals(0.25, out[0].durationBeats, 1e-9)
        assertEquals(1.0, out[1].startBeat, 1e-9) // 100/96 = 1.04 -> 1.0
        for (x in out) {
            assertEquals(0.0, (x.startBeat * 4) % 1.0, 1e-9)
            assertEquals(0.0, (x.durationBeats * 4) % 1.0, 1e-9)
            assertTrue(x.durationBeats >= 0.25)
        }
    }

    @Test fun transposesWholePieceIntoRange() {
        val f = file(listOf(n(100, 0.0, 1.0), n(105, 1.0, 1.0)))
        val s = run(f)
        assertEquals(listOf(88, 93), notes(s).map { it.midi })
        assertTrue(s.warnings.any { it.contains("Transposed 1 octave down") })
        val low = file(listOf(n(20, 0.0, 1.0), n(30, 1.0, 1.0)))
        val s2 = run(low)
        assertEquals(listOf(44, 54), notes(s2).map { it.midi })
        assertTrue(s2.warnings.any { it.contains("2 octaves up") })
    }

    @Test fun wideRangeIsFoldedAndReported() {
        val f = file(listOf(n(20, 0.0, 1.0), n(110, 1.0, 1.0)))
        val s = run(f)
        assertTrue(notes(s).all { it.midi in 36..96 })
        assertTrue(s.warnings.any { it.contains("outside the playable range") })
    }

    @Test fun trimsAtBarLineByBeats() {
        val list = (0 until 40).map { n(60 + it % 5, it * 1.0, 1.0) }
        val s = run(file(list), maxBeats = 16)
        assertEquals(16, s.noteCount)
        assertEquals(4, s.bars)
        assertTrue(s.warnings.any { it.contains("first 4 bars") })
    }

    @Test fun trimsByNoteCountAtBarLine() {
        val list = (0 until 100).map { n(60 + it % 5, it * 0.25, 0.25) } // 4 notes per beat = 16 per bar
        val s = run(file(list), maxNotes = 40)
        assertEquals(32, s.noteCount) // 2 bars; a 3rd would give 48 > 40
        assertEquals(2, s.bars)
    }

    @Test fun leadingEmptyBarsAreRemoved() {
        val s = run(file(listOf(n(60, 8.0, 1.0), n(62, 9.0, 1.0))))
        assertEquals(0.0, notes(s)[0].startBeat, 1e-9)
    }

    @Test fun tempoAndTimeSignature() {
        val s = run(file(listOf(n(60, 0.0, 1.0)), tempo = 300.0, num = 6, den = 8))
        assertEquals(200, s.bpm)
        assertEquals(3, s.lesson.melody!!.beatsPerBar)
        assertTrue(s.warnings.any { it.contains("tempo") })
        assertEquals(40, run(file(listOf(n(60, 0.0, 1.0)), tempo = 10.0)).bpm)
    }

    @Test fun titleAndLessonShape() {
        val f = file(listOf(n(60, 0.0, 1.0)))
        assertEquals("My Song", run(f, name = " My Song ").lesson.title)
        val s = run(f, name = "")
        assertEquals("file", s.lesson.title) // generic "T0" track name is not used... falls back to file name
        assertTrue(s.lesson.goal.startsWith("Learn this song you imported"))
    }

    @Test fun idIsDeterministicAndDependsOnModeAndTracks() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        assertEquals(SongImporter.hashBytes(bytes), SongImporter.hashBytes(byteArrayOf(1, 2, 3, 4)))
        assertTrue(SongImporter.hashBytes(bytes) != SongImporter.hashBytes(byteArrayOf(1, 2, 3, 5)))
        val f = file(listOf(n(60, 0.0, 1.0)), listOf(n(62, 0.0, 1.0)))
        val a = run(f).lesson.id
        assertEquals(a, run(f).lesson.id)
        assertTrue(a.startsWith("imp-abc-"))
        assertTrue(a != run(f, ImportMode.BOTH_HANDS).lesson.id)
        assertTrue(a != run(f, tracks = setOf(0)).lesson.id)
    }

    @Test fun noSelectedTracksFails() {
        val f = file(listOf(n(60, 0.0, 1.0)))
        assertTrue(SongImporter.import(f, "h", ImportOptions(emptySet())) is ImportOutcome.Failure)
    }
}
