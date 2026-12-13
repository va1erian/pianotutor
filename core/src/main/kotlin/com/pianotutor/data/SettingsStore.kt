package com.pianotutor.data

import com.pianotutor.music.NoteNaming
import com.pianotutor.music.Notes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persists [ViewPrefs] in a [KeyValueStore] and exposes them as a [StateFlow].
 * Keeps the global [Notes.naming] in sync (at startup and on every change), so that every
 * `Notes.name(...)` call in the app follows the learner's letters / solfege choice.
 */
class SettingsStore(private val sp: KeyValueStore) {
    private val _prefs = MutableStateFlow(load())
    val prefs: StateFlow<ViewPrefs> = _prefs.asStateFlow()

    init {
        Notes.naming = _prefs.value.noteNaming
    }

    @Synchronized
    fun update(transform: (ViewPrefs) -> ViewPrefs) {
        val next = sanitize(transform(_prefs.value))
        save(next)
        // Set the global naming first so recompositions triggered by the new state already see it.
        Notes.naming = next.noteNaming
        _prefs.value = next
    }

    private fun load(): ViewPrefs {
        val d = ViewPrefs()
        val naming = runCatching { NoteNaming.valueOf(sp.getString(K_NAMING, d.noteNaming.name) ?: d.noteNaming.name) }
            .getOrDefault(d.noteNaming)
        return sanitize(
            ViewPrefs(
                showPianoRoll = sp.getBoolean(K_ROLL, d.showPianoRoll),
                showHands = sp.getBoolean(K_HANDS, d.showHands),
                showScore = sp.getBoolean(K_SCORE, d.showScore),
                showStatus = sp.getBoolean(K_STATUS, d.showStatus),
                showNoteNames = sp.getBoolean(K_NAMES, d.showNoteNames),
                metronome = sp.getBoolean(K_METRONOME, d.metronome),
                muted = sp.getBoolean(K_MUTED, d.muted),
                echoPlayedNotes = sp.getBoolean(K_ECHO, d.echoPlayedNotes),
                noteNaming = naming,
                strictness = sp.getInt(K_STRICT, d.strictness),
            )
        )
    }

    private fun save(p: ViewPrefs) {
        sp.edit {
            putBoolean(K_ROLL, p.showPianoRoll)
            putBoolean(K_HANDS, p.showHands)
            putBoolean(K_SCORE, p.showScore)
            putBoolean(K_STATUS, p.showStatus)
            putBoolean(K_NAMES, p.showNoteNames)
            putBoolean(K_METRONOME, p.metronome)
            putBoolean(K_MUTED, p.muted)
            putBoolean(K_ECHO, p.echoPlayedNotes)
            putString(K_NAMING, p.noteNaming.name)
            putInt(K_STRICT, p.strictness)
        }
    }

    private fun sanitize(p: ViewPrefs) = p.copy(strictness = p.strictness.coerceIn(0, 2))

    companion object {
        /** Storage name; on Android this is the SharedPreferences file. */
        const val FILE = "piano_tutor_settings"
        private const val K_ROLL = "show_piano_roll"
        private const val K_HANDS = "show_hands"
        private const val K_SCORE = "show_score"
        private const val K_STATUS = "show_status"
        private const val K_NAMES = "show_note_names"
        private const val K_METRONOME = "metronome"
        private const val K_ECHO = "echo_played_notes"
        private const val K_MUTED = "muted"
        private const val K_NAMING = "note_naming"
        private const val K_STRICT = "strictness"
    }
}
