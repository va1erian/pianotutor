package com.pianotutor.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.pianotutor.engine.InputHub
import com.pianotutor.engine.nowNanos
import com.pianotutor.engine.KeyEvent as NoteEvent

/**
 * Plays notes from the computer keyboard so chords are possible without a touchscreen or MIDI keyboard.
 * Home row = white keys starting at C (A S D F G H J K L ;), the row above = black keys (W E, T Y U, O P).
 * Z and X move the range down or up one octave.
 */
class ComputerKeyboard {
    private var baseC = 60
    private val down = HashMap<Key, Int>() // key -> midi note it started, so octave changes cannot strand notes

    /** Returns true when the event was used. Call only for keys no text field consumed. */
    fun onKeyEvent(e: KeyEvent): Boolean {
        if (e.isCtrlPressed || e.isAltPressed || e.isMetaPressed) return false // shortcuts are not notes
        if (e.type == KeyEventType.KeyDown && down.isEmpty()) {
            when (e.key) {
                Key.Z -> { baseC = (baseC - 12).coerceAtLeast(24); return true }
                Key.X -> { baseC = (baseC + 12).coerceAtMost(96); return true }
            }
        }
        val offset = OFFSETS[e.key] ?: return false
        when (e.type) {
            KeyEventType.KeyDown -> if (e.key !in down) { // ignore auto-repeat
                val midi = baseC + offset
                down[e.key] = midi
                InputHub.emit(NoteEvent(midi, 90, true, nowNanos()))
            }
            KeyEventType.KeyUp -> down.remove(e.key)?.let { InputHub.emit(NoteEvent(it, 0, false, nowNanos())) }
        }
        return true
    }

    /** Forgets held keys (their notes are released by InputHub.clearHeld on focus loss). */
    fun reset() = down.clear()

    private companion object {
        val OFFSETS: Map<Key, Int> = mapOf(
            Key.A to 0, Key.W to 1, Key.S to 2, Key.E to 3, Key.D to 4, Key.F to 5, Key.T to 6, Key.G to 7,
            Key.Y to 8, Key.H to 9, Key.U to 10, Key.J to 11, Key.K to 12, Key.O to 13, Key.L to 14, Key.P to 15,
            Key.Semicolon to 16,
        )
    }
}
