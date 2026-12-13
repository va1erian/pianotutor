package com.pianotutor.ui.components

import com.pianotutor.music.Lesson

/**
 * Pure staff notation maths. A "step" is a diatonic position: C4 (middle C) = 0, D4 = 1, ...
 * Sharps share the step of the natural below (C#4 = 0 with a sharp sign).
 */
object StaffSteps {
    const val TREBLE_BOTTOM = 2   // E4
    const val TREBLE_TOP = 10     // F5
    const val BASS_BOTTOM = -10   // G2
    const val BASS_TOP = -2       // A3
    const val TREBLE_MIDDLE = 6   // B4
    const val BASS_MIDDLE = -6    // D3
    const val TREBLE_G_LINE = 4
    const val BASS_F_LINE = -4
}

enum class StaffLayout { TREBLE, BASS, GRAND }

private val STEP_IN_OCTAVE = intArrayOf(0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6)

/** Diatonic step of a midi note, C4 (60) = 0. */
fun staffStep(midi: Int): Int = Math.floorDiv(midi, 12) * 7 + STEP_IN_OCTAVE[Math.floorMod(midi, 12)] - 35

/** True when the note is drawn with a sharp sign. */
fun needsSharp(midi: Int): Boolean = com.pianotutor.music.Notes.isBlack(midi)

/** Steps (always on lines) where ledger lines are needed for a note at [step], given a staff's line range. */
fun ledgerLineSteps(step: Int, bottomLine: Int, topLine: Int): List<Int> {
    val out = ArrayList<Int>()
    var l = bottomLine - 2
    while (l >= step) { out.add(l); l -= 2 }
    l = topLine + 2
    while (l <= step) { out.add(l); l += 2 }
    return out
}

/** Notehead / stem / flags / dots for a duration in beats (quarter = 1). */
data class NoteShape(val open: Boolean, val stem: Boolean, val flags: Int, val dots: Int)

fun noteShapeFor(durationBeats: Double): NoteShape {
    val bases = doubleArrayOf(4.0, 2.0, 1.0, 0.5, 0.25)
    var base = 0.25
    for (b in bases) if (durationBeats >= b * 0.99) { base = b; break }
    val dotted = durationBeats >= base * 1.4 && durationBeats < base * 1.9
    val dots = if (dotted) 1 else 0
    return when (base) {
        4.0 -> NoteShape(open = true, stem = false, flags = 0, dots = dots)
        2.0 -> NoteShape(open = true, stem = true, flags = 0, dots = dots)
        1.0 -> NoteShape(open = false, stem = true, flags = 0, dots = dots)
        0.5 -> NoteShape(open = false, stem = true, flags = 1, dots = dots)
        else -> NoteShape(open = false, stem = true, flags = 2, dots = dots)
    }
}

/** Treble if every note is at/above middle C, bass if every note is below, grand staff otherwise. */
fun staffLayoutFor(lesson: Lesson): StaffLayout {
    val m = lesson.allMidi
    val hasHigh = m.any { it >= 60 }
    val hasLow = m.any { it < 60 }
    return when {
        hasHigh && hasLow -> StaffLayout.GRAND
        hasLow -> StaffLayout.BASS
        else -> StaffLayout.TREBLE
    }
}

/** Treble clef for notes at/above middle C when a grand staff is used. */
fun isTrebleNote(midi: Int): Boolean = midi >= 60
