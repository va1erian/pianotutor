package com.pianotutor.content

import com.pianotutor.music.ChordShape
import com.pianotutor.music.ChordStep
import com.pianotutor.music.Hand
import com.pianotutor.music.NoteEvent

/**
 * Tiny authoring notation for melodies.
 * Spec = whitespace separated tokens, '|' is ignored (bar line, readability only).
 *   `C4`        quarter note, finger derived from the hand position anchor
 *   `C4:2`      duration in beats (0.5, 1.5, ...)
 *   `F#4/3:1`   explicit finger (required for black keys)
 *   `r:2`       rest of 2 beats
 */
internal object Dsl {
    private val pcOf = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
    private val whiteIndexInOctave = intArrayOf(0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6)
    private val blackPcs = setOf(1, 3, 6, 8, 10)

    fun midi(name: String): Int {
        val letter = name[0]
        var i = 1
        var acc = 0
        if (i < name.length && name[i] == '#') { acc = 1; i++ } else if (i < name.length && name[i] == 'b') { acc = -1; i++ }
        val octave = name.substring(i).toInt()
        return 12 * (octave + 1) + pcOf.getValue(letter) + acc
    }

    private fun whiteIndex(midi: Int): Int {
        require(midi % 12 !in blackPcs) { "black key has no white index: $midi" }
        return (midi / 12) * 7 + whiteIndexInOctave[midi % 12]
    }

    /**
     * Parses a spec into notes for one hand starting at [start].
     * [anchor]: right hand = note under the thumb (finger 1), left hand = note under the pinky (finger 5);
     * white keys without explicit finger get finger = distance in white keys from the anchor.
     */
    fun seq(hand: Hand, spec: String, anchor: String? = null, start: Double = 0.0): List<NoteEvent> {
        val out = ArrayList<NoteEvent>()
        var t = start
        val anchorIdx = anchor?.let { whiteIndex(midi(it)) }
        for (raw in spec.split(' ', '\n', '\t').filter { it.isNotBlank() && it != "|" }) {
            val durPart = raw.substringAfter(':', "")
            val head = raw.substringBefore(':')
            val dur = if (durPart.isEmpty()) 1.0 else durPart.toDouble()
            if (head == "r") { t += dur; continue }
            val fingerPart = head.substringAfter('/', "")
            val noteName = head.substringBefore('/')
            val m = midi(noteName)
            val finger = when {
                fingerPart.isNotEmpty() -> fingerPart.toInt()
                anchorIdx != null -> {
                    val d = whiteIndex(m) - anchorIdx
                    if (hand == Hand.RIGHT) 1 + d else 5 - d
                }
                else -> error("no finger for $raw")
            }
            require(finger in 1..5) { "finger $finger out of range for $raw in '$spec'" }
            out += NoteEvent(m, t, dur, hand, finger)
            t += dur
        }
        return out
    }

    fun right(spec: String, anchor: String? = null, start: Double = 0.0) = seq(Hand.RIGHT, spec, anchor, start)
    fun left(spec: String, anchor: String? = null, start: Double = 0.0) = seq(Hand.LEFT, spec, anchor, start)

    /** Merge voices/hands into one list sorted by start beat (stable, then by pitch). */
    fun mix(vararg parts: List<NoteEvent>): List<NoteEvent> =
        parts.toList().flatten().sortedWith(compareBy({ it.startBeat }, { it.midi }))

    // ---- chords ----
    fun shape(name: String, hand: Hand, notes: String, fingers: String): ChordShape =
        ChordShape(name, notes.split(' ').filter { it.isNotBlank() }.map(::midi), hand,
            fingers.split(' ').filter { it.isNotBlank() }.map { it.toInt() })

    class StepBuilder {
        private var t = 0.0
        val steps = ArrayList<ChordStep>()
        /** Plays [shape] for [hold] beats and advances the cursor by [length] (hold <= length leaves a release gap). */
        fun add(shape: ChordShape, length: Double, hold: Double = length): StepBuilder {
            require(hold <= length)
            steps += ChordStep(shape, t, hold)
            t += length
            return this
        }
        fun gap(beats: Double): StepBuilder { t += beats; return this }
    }

    fun steps(block: StepBuilder.() -> Unit): List<ChordStep> = StepBuilder().apply(block).steps
}
