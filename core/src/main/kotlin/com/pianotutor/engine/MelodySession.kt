package com.pianotutor.engine

import com.pianotutor.music.Lesson

/**
 * Mode 1 session: one target per written note. In FREE_PLAY, notes sharing a start beat
 * (two hands) form a group that must be played completely, in any order, before advancing.
 */
internal class MelodySession(lesson: Lesson, synth: NoteSynth, clicks: ClickPlayer) :
    BasePracticeSession(
        lesson, synth, clicks,
        items = requireNotNull(lesson.melody) { "MelodySession needs a melody lesson" }.notes.map {
            Item(it.startBeat, it.durationBeats, listOf(it.midi), listOf(it.finger))
        },
        setBased = false,
    )
