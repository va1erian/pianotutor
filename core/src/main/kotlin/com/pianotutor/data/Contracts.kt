package com.pianotutor.data

import com.pianotutor.music.NoteNaming

/** Which optional views are visible. All independent. */
data class ViewPrefs(
    val showPianoRoll: Boolean = true,
    val showHands: Boolean = true,       // hand placement / finger numbers on keyboard
    val showScore: Boolean = true,
    val showStatus: Boolean = true,
    val showNoteNames: Boolean = false,  // labels on keys
    val metronome: Boolean = true,
    val muted: Boolean = false,          // silence ALL app sound (demo, metronome, echo) to hear only a real keyboard
    val echoPlayedNotes: Boolean = true, // play synth sound for the player's own keys (turn off for real piano with speakers)
    val noteNaming: NoteNaming = NoteNaming.LETTERS, // LETTERS (C D E) or SOLFEGE (Do R\u00e9 Mi)
    val strictness: Int = 1,             // 0 easy, 1 normal, 2 strict timing windows
)

data class LessonProgress(val stars: Int = 0, val bestAccuracy: Int = 0, val passedFreePlay: Boolean = false, val attempts: Int = 0)

data class PracticeStats(val streakDays: Int = 0, val totalMinutes: Int = 0, val lastPracticeDay: Long = 0)
