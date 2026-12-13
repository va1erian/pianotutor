package com.pianotutor.music

/** Hand that plays a note. */
enum class Hand { LEFT, RIGHT }

/** One written note. Time unit = beats (quarter note = 1.0), measured from the start of the piece. */
data class NoteEvent(
    val midi: Int,                 // 60 = middle C
    val startBeat: Double,
    val durationBeats: Double,
    val hand: Hand = Hand.RIGHT,
    val finger: Int? = null,       // 1 = thumb .. 5 = pinky
)

/** A melody exercise (mode 1). Notes sorted by startBeat. */
data class Melody(
    val id: String,
    val title: String,
    val bpm: Int,                  // reference tempo (100%)
    val beatsPerBar: Int = 4,
    val notes: List<NoteEvent>,
    val keyName: String = "C major",
) {
    val totalBeats: Double get() = notes.maxOfOrNull { it.startBeat + it.durationBeats } ?: 0.0
}

/** A chord shape: the exact set of midi notes to hold together. */
data class ChordShape(
    val name: String,              // e.g. "C", "Am", "G/B", "G7"
    val notes: List<Int>,          // midi notes ascending
    val hand: Hand = Hand.RIGHT,
    val fingers: List<Int> = emptyList(), // same order as notes
)

/** A chord to play at a time. */
data class ChordStep(val chord: ChordShape, val startBeat: Double, val durationBeats: Double)

/** A chord exercise (mode 2): one or more chord steps (a progression). */
data class ChordExercise(
    val id: String,
    val title: String,
    val bpm: Int,
    val beatsPerBar: Int = 4,
    val steps: List<ChordStep>,
) {
    val totalBeats: Double get() = steps.maxOfOrNull { it.startBeat + it.durationBeats } ?: 0.0
}

/** What a lesson teaches; exactly one of melody/chords is set. */
enum class LessonKind { MELODY, CHORD }

data class Lesson(
    val id: String,                // globally unique, stable (used for saved progress)
    val kind: LessonKind,
    val title: String,
    val goal: String,              // one-sentence didactic goal shown to the learner
    val tips: List<String>,        // short teaching tips shown before starting
    val handPositionHint: String,  // e.g. "Right thumb on middle C"
    val melody: Melody? = null,
    val chords: ChordExercise? = null,
) {
    init { require((melody != null) xor (chords != null)) }
    val bpm: Int get() = melody?.bpm ?: chords!!.bpm
    val beatsPerBar: Int get() = melody?.beatsPerBar ?: chords!!.beatsPerBar
    val totalBeats: Double get() = melody?.totalBeats ?: chords!!.totalBeats
    /** All midi notes used (for choosing a visible keyboard range). */
    val allMidi: List<Int> get() = melody?.notes?.map { it.midi } ?: chords!!.steps.flatMap { it.chord.notes }
}

/** A stage groups lessons of similar difficulty. stage.number starts at 1. */
data class Stage(
    val number: Int,
    val kind: LessonKind,
    val title: String,
    val description: String,
    val lessons: List<Lesson>,
)

/** How note names are displayed. */
enum class NoteNaming { LETTERS, SOLFEGE }

object Notes {
    private val LETTERS = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val SOLFEGE = arrayOf("Do", "Do#", "R\u00e9", "R\u00e9#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")
    /** Global display preference, set from settings at startup / on change. */
    @Volatile var naming: NoteNaming = NoteNaming.LETTERS

    fun name(midi: Int, withOctave: Boolean = true, naming: NoteNaming = this.naming): String {
        val pc = ((midi % 12) + 12) % 12
        val base = if (naming == NoteNaming.LETTERS) LETTERS[pc] else SOLFEGE[pc]
        return base + if (withOctave) (midi / 12 - 1).toString() else ""
    }
    fun isBlack(midi: Int): Boolean = ((midi % 12) + 12) % 12 in intArrayOf(1, 3, 6, 8, 10)
    fun pitchClass(midi: Int, naming: NoteNaming = this.naming): String = name(midi, false, naming)
    /** Chord root/name text: converts a letter chord name like "Am", "G7", "F#m" to the current naming. */
    fun chordName(letterName: String, naming: NoteNaming = this.naming): String {
        if (naming == NoteNaming.LETTERS || letterName.isEmpty()) return letterName
        val map = mapOf('C' to "Do", 'D' to "R\u00e9", 'E' to "Mi", 'F' to "Fa", 'G' to "Sol", 'A' to "La", 'B' to "Si")
        fun conv(part: String): String {
            if (part.isEmpty()) return part
            val root = map[part[0]] ?: return part
            return root + part.substring(1)
        }
        // handle slash chords: "G/B" -> "Sol/Si"
        return letterName.split("/").joinToString("/") { conv(it) }
    }
}
