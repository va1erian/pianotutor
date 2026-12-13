package com.pianotutor.engine

import com.pianotutor.music.Lesson
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A key press/release from any source (USB MIDI or on-screen keyboard). */
data class KeyEvent(val midi: Int, val velocity: Int, val down: Boolean, val timeNanos: Long)

/** Single place every input source publishes to; consumers subscribe. */
object InputHub {
    private val _events = MutableSharedFlow<KeyEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<KeyEvent> = _events.asSharedFlow()
    private val _held = MutableStateFlow<Set<Int>>(emptySet())
    /** Currently held midi notes (all sources). */
    val held: StateFlow<Set<Int>> = _held.asStateFlow()

    @Synchronized
    fun emit(e: KeyEvent) {
        _held.update { if (e.down) it + e.midi else it - e.midi }
        _events.tryEmit(e)
    }

    /** Releases every held note, publishing a key-up event for each so event consumers do not keep stuck notes. */
    @Synchronized
    fun clearHeld() {
        val now = _held.value
        _held.value = emptySet()
        for (m in now) _events.tryEmit(KeyEvent(m, 0, false, System.nanoTime()))
    }
}

/** Polyphonic note playback. Implemented by AudioEngine. Must be callable from any thread. */
interface NoteSynth {
    fun noteOn(midi: Int, velocity: Int = 90)
    fun noteOff(midi: Int)
    fun allNotesOff()
    fun release()
}

/** Metronome click sink. accent=true on beat 1 of the bar. */
interface ClickPlayer { fun click(accent: Boolean) }

/** State of connected MIDI hardware, shown in the status bar. */
data class MidiStatus(val supported: Boolean, val deviceNames: List<String>, val connected: Boolean)

/** Hardware MIDI input of the platform. Implementations publish note on/off to [InputHub]. */
interface MidiInput {
    val status: StateFlow<MidiStatus>
    fun start()
    fun stop()
}

enum class Phase { INTRO, LISTEN, FREE_PLAY, TEMPO, RESULT }

enum class TargetStatus { PENDING, ACTIVE, HIT, EARLY_OR_LATE, MISSED }

/** Immutable snapshot the UI renders. Index of `targets` = index of note (melody) or step (chord) in the lesson. */
data class SessionState(
    val lesson: Lesson,
    val phase: Phase = Phase.INTRO,
    val tempoPercent: Int = 100,           // current speed in TEMPO phase (e.g. 50,70,85,100); 100 otherwise
    val tempoLadder: List<Int> = listOf(50, 70, 85, 100),
    val running: Boolean = false,
    val currentBeat: Double = 0.0,         // playhead in beats (LISTEN & TEMPO); in FREE_PLAY = beat of the next expected target
    val targets: List<TargetStatus> = emptyList(),
    val expectedNow: Set<Int> = emptySet(),// midi notes the player should play right now (for hand-placement highlight / hints)
    val wrongNotes: Set<Int> = emptySet(),  // midi notes recently played wrongly (flash red)
    val countInBeats: Int = 0,             // >0 while a count-in is running (value = beats remaining)
    val accuracyPercent: Int = 0,          // hit rate of the current attempt
    val streak: Int = 0,                   // consecutive correct targets
    val attempt: Int = 1,
    val stars: Int = 0,                    // 0..3, valid in RESULT
    val passedPhase: Boolean = false,      // valid when the attempt ended
    val message: String = "",              // short coaching text ("Great!", "Expected E, you played F")
)

/** One practice run of a lesson. Pure logic: time is injected through tick(), so it is unit-testable. */
interface PracticeSession {
    val state: StateFlow<SessionState>
    /** Half-width of the on-time window in the tempo phase, in beats. */
    var timingWindowBeats: Double
    /** Whether the session sounds the player's own key presses. */
    var echoPlayerNotes: Boolean
    /** Begin / advance from INTRO: starts LISTEN. */
    fun start()
    /** Called every frame by the UI with a monotonic clock (System.nanoTime()). Drives playhead, auto-demo, metronome, misses. */
    fun tick(nowNanos: Long)
    /** Player input. */
    fun onKey(e: KeyEvent)
    /** Skip LISTEN, or move to the next phase if the current one was passed. */
    fun next()
    /** Retry the current phase (new attempt). */
    fun retry()
    /** Replay the demo (LISTEN). */
    fun listenAgain()
    fun setMetronome(enabled: Boolean)
    fun stop()
}

/** Creates sessions; implemented in engine/SessionFactory.kt. */
interface SessionFactory {
    fun create(lesson: Lesson, synth: NoteSynth, clicks: ClickPlayer): PracticeSession
}

/** Monotonic clock used for key events and session ticks. */
fun nowNanos(): Long = System.nanoTime()
