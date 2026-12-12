package com.pianotutor.ui.components

import com.pianotutor.engine.SessionState
import com.pianotutor.music.Hand

/** Which hand / finger should play a key. finger = null when unknown. */
data class FingerHint(val hand: Hand, val finger: Int?)

/** Hints (hand colour + finger number) for the currently expected notes, taken from the lesson data. */
fun fingerHintsFor(state: SessionState): Map<Int, FingerHint> {
    if (state.expectedNow.isEmpty()) return emptyMap()
    val beat = state.currentBeat
    fun distance(start: Double, dur: Double): Double = when {
        beat < start -> start - beat
        beat > start + dur -> beat - (start + dur)
        else -> 0.0
    }
    val best = HashMap<Int, Pair<Double, FingerHint>>()
    fun offer(midi: Int, d: Double, hint: FingerHint) {
        if (midi !in state.expectedNow) return
        val cur = best[midi]
        if (cur == null || d < cur.first) best[midi] = d to hint
    }
    state.lesson.melody?.notes?.forEach { n ->
        offer(n.midi, distance(n.startBeat, n.durationBeats), FingerHint(n.hand, n.finger))
    }
    state.lesson.chords?.steps?.forEach { step ->
        val d = distance(step.startBeat, step.durationBeats)
        step.chord.notes.forEachIndexed { i, midi ->
            offer(midi, d, FingerHint(step.chord.hand, step.chord.fingers.getOrNull(i)))
        }
    }
    val result = HashMap<Int, FingerHint>()
    for (m in state.expectedNow) result[m] = best[m]?.second ?: FingerHint(Hand.RIGHT, null)
    return result
}
