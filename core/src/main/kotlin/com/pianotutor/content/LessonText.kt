package com.pianotutor.content

import com.pianotutor.music.NoteNaming
import com.pianotutor.music.Notes

/**
 * Lesson texts are written in a naming-neutral way with placeholder tokens, rendered at display time:
 *  - `{C4}`, `{F#4}`, `{Bb3}`  note with octave   -> "C4" / "Do4"
 *  - `{C}`, `{F#}`, `{Bb}`     pitch class only    -> "C" / "Do"
 *  - `{chord:Am}`, `{chord:G/B}`, `{chord:G7}` chord names -> "Am" / "Lam"
 * The UI calls [render] on every lesson title, goal, tip, hint and on Melody.keyName.
 */
object LessonText {
    private val chordToken = Regex("\\{chord:([^}]+)\\}")
    private val noteToken = Regex("\\{([A-G])([#b]?)(-?\\d)?\\}")
    private val naturalPitchClass = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)

    fun render(s: String, naming: NoteNaming = Notes.naming): String {
        if ('{' !in s) return s
        val withChords = chordToken.replace(s) { Notes.chordName(it.groupValues[1], naming) }
        return noteToken.replace(withChords) { m ->
            val letter = m.groupValues[1][0]
            val natural = Notes.pitchClass(naturalPitchClass.getValue(letter), naming)
            natural + m.groupValues[2] + m.groupValues[3]
        }
    }

    /** Convenience: render a list of strings. */
    fun render(list: List<String>, naming: NoteNaming = Notes.naming): List<String> = list.map { render(it, naming) }
}
