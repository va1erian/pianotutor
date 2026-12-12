package com.pianotutor.engine

import com.pianotutor.music.ChordExercise
import com.pianotutor.music.ChordShape
import com.pianotutor.music.ChordStep
import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Melody
import com.pianotutor.music.NoteEvent

class FakeSynth : NoteSynth {
    val calls = mutableListOf<String>()
    override fun noteOn(midi: Int, velocity: Int) { calls += "on:$midi" }
    override fun noteOff(midi: Int) { calls += "off:$midi" }
    override fun allNotesOff() { calls += "all" }
    override fun release() { calls += "release" }
}

class FakeClicks : ClickPlayer {
    val clicks = mutableListOf<Boolean>()
    override fun click(accent: Boolean) { clicks += accent }
}

/** Manual clock driving a session; 120 bpm lessons => 1 beat = 500 ms at 100%. */
class Harness(val session: PracticeSession, val synth: FakeSynth, val clicks: FakeClicks) {
    var now = 1_000_000_000L
    val st: SessionState get() = session.state.value

    init { session.tick(now) }

    fun advanceMs(ms: Int, stepMs: Int = 10) {
        var left = ms
        while (left > 0) {
            val s = minOf(stepMs, left)
            now += s * 1_000_000L
            session.tick(now)
            left -= s
        }
    }

    fun press(midi: Int) = session.onKey(KeyEvent(midi, 80, true, now))
    fun release(midi: Int) = session.onKey(KeyEvent(midi, 0, false, now))
    fun tap(midi: Int) { press(midi); release(midi) }

    /** Ticks until the playhead reaches [beat]. */
    fun runToBeat(beat: Double) {
        var guard = 0
        while (st.currentBeat < beat - 1e-9 && st.running && guard++ < 100000) advanceMs(10)
    }
}

fun melodyLesson(notes: List<NoteEvent>, bpm: Int = 120) = Lesson(
    id = "t-m", kind = LessonKind.MELODY, title = "t", goal = "g", tips = emptyList(), handPositionHint = "h",
    melody = Melody("t-m", "t", bpm, 4, notes),
)

fun chordLesson(steps: List<ChordStep>, bpm: Int = 120) = Lesson(
    id = "t-c", kind = LessonKind.CHORD, title = "t", goal = "g", tips = emptyList(), handPositionHint = "h",
    chords = ChordExercise("t-c", "t", bpm, 4, steps),
)

fun cde() = listOf(
    NoteEvent(60, 0.0, 1.0, Hand.RIGHT, 1),
    NoteEvent(62, 1.0, 1.0, Hand.RIGHT, 2),
    NoteEvent(64, 2.0, 1.0, Hand.RIGHT, 3),
)

fun harnessFor(lesson: Lesson): Harness {
    val s = FakeSynth(); val c = FakeClicks()
    return Harness(DefaultSessionFactory.create(lesson, s, c), s, c)
}
