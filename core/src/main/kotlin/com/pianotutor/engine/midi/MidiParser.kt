package com.pianotutor.engine.midi

/**
 * Pure Kotlin parser for a raw MIDI byte stream (as delivered by android.media.midi receivers).
 *
 * Handles running status, messages split across several [feed] calls, several messages in one
 * call, note-on with velocity 0 (reported as note-off), and ignores system real-time (clock,
 * active sensing, ...) and system exclusive data. Sustain pedal and other controllers are ignored,
 * except "all sound off" / "all notes off" which are reported through [onAllNotesOff].
 */
class MidiParser(
    private val onNote: (channel: Int, note: Int, velocity: Int, down: Boolean) -> Unit,
    private val onAllNotesOff: (channel: Int) -> Unit = {},
) {
    private var runningStatus = 0      // last channel status byte, 0 = none
    private var inSysex = false
    private var data1 = 0
    private var dataCount = 0

    fun reset() {
        runningStatus = 0
        inSysex = false
        dataCount = 0
    }

    fun feed(data: ByteArray, offset: Int = 0, count: Int = data.size - offset) {
        val end = offset + count
        for (i in offset until end) feedByte(data[i].toInt() and 0xFF)
    }

    private fun feedByte(b: Int) {
        when {
            b >= 0xF8 -> Unit // real-time: may appear anywhere, never disturbs state
            b >= 0xF0 -> {
                // system common / sysex start / sysex end: cancels running status
                inSysex = b == 0xF0
                runningStatus = 0
                dataCount = 0
            }
            b >= 0x80 -> {
                inSysex = false
                runningStatus = b
                dataCount = 0
            }
            else -> {
                if (inSysex || runningStatus == 0) return
                val needed = dataBytesFor(runningStatus)
                if (dataCount == 0) data1 = b
                dataCount++
                if (dataCount == needed) {
                    dataCount = 0
                    dispatch(runningStatus, data1, b)
                }
            }
        }
    }

    private fun dataBytesFor(status: Int): Int = when (status and 0xF0) {
        0xC0, 0xD0 -> 1
        else -> 2
    }

    private fun dispatch(status: Int, d1: Int, d2: Int) {
        val channel = status and 0x0F
        when (status and 0xF0) {
            0x80 -> onNote(channel, d1, d2, false)
            0x90 -> onNote(channel, d1, d2, d2 != 0)
            0xB0 -> if (d1 == 120 || d1 == 123) onAllNotesOff(channel)
        }
    }
}
