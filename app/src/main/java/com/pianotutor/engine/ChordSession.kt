package com.pianotutor.engine

import com.pianotutor.music.Lesson

/** Mode 2 session: one target per chord step; a step is done when all its notes are held together (any order). */
internal class ChordSession(lesson: Lesson, synth: NoteSynth, clicks: ClickPlayer) :
    BasePracticeSession(
        lesson, synth, clicks,
        items = requireNotNull(lesson.chords) { "ChordSession needs a chord lesson" }.steps.map {
            Item(
                it.startBeat, it.durationBeats, it.chord.notes,
                it.chord.notes.indices.map { i -> it.chord.fingers.getOrNull(i) },
                chordName = it.chord.name.takeIf { _ -> it.chord.notes.size > 1 },
            )
        },
        setBased = true,
    )
