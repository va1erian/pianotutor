package com.pianotutor.engine

import com.pianotutor.engine.midi.MidiParser
import org.junit.Assert.assertEquals
import org.junit.Test

class MidiParserTest {
    private val events = mutableListOf<String>()
    private val parser = MidiParser(
        onNote = { ch, n, v, down -> events += "${if (down) "on" else "off"}:$ch:$n:$v" },
        onAllNotesOff = { ch -> events += "alloff:$ch" },
    )

    private fun feed(vararg b: Int) = parser.feed(ByteArray(b.size) { b[it].toByte() })

    @Test fun noteOnAndOff() {
        feed(0x90, 60, 100, 0x80, 60, 40)
        assertEquals(listOf("on:0:60:100", "off:0:60:40"), events)
    }

    @Test fun noteOnVelocityZeroIsNoteOff() {
        feed(0x91, 64, 0)
        assertEquals(listOf("off:1:64:0"), events)
    }

    @Test fun runningStatus() {
        feed(0x90, 60, 90, 62, 91, 64, 0)
        assertEquals(listOf("on:0:60:90", "on:0:62:91", "off:0:64:0"), events)
    }

    @Test fun messageSplitAcrossPackets() {
        feed(0x90)
        feed(60)
        assertEquals(emptyList<String>(), events)
        feed(100, 62)
        feed(80)
        assertEquals(listOf("on:0:60:100", "on:0:62:80"), events)
    }

    @Test fun multipleMessagesInOnePacket() {
        feed(0x90, 60, 90, 0x90, 64, 90, 0x80, 60, 0, 0x80, 64, 0)
        assertEquals(4, events.size)
        assertEquals("off:0:64:0", events[3])
    }

    @Test fun realTimeBytesAreIgnoredEvenInsideMessages() {
        feed(0xF8, 0x90, 60, 0xF8, 100, 0xFE, 0xF8)
        assertEquals(listOf("on:0:60:100"), events)
    }

    @Test fun realTimeDoesNotBreakRunningStatus() {
        feed(0x90, 60, 100, 0xF8, 62, 100)
        assertEquals(listOf("on:0:60:100", "on:0:62:100"), events)
    }

    @Test fun sysexIsSkippedAndCancelsRunningStatus() {
        feed(0xF0, 0x7E, 0x00, 0x09, 0x01, 0xF7)
        feed(60, 100) // orphan data after sysex: no running status
        assertEquals(emptyList<String>(), events)
        feed(0x90, 61, 100)
        assertEquals(listOf("on:0:61:100"), events)
    }

    @Test fun sysexData_lookingLikeNotesIsNotParsed() {
        feed(0x90, 60, 100, 0xF0, 60, 100, 0xF7, 0x90, 62, 100)
        assertEquals(listOf("on:0:60:100", "on:0:62:100"), events)
    }

    @Test fun statusByteTerminatesUnfinishedSysex() {
        feed(0xF0, 1, 2, 3, 0x90, 60, 100)
        assertEquals(listOf("on:0:60:100"), events)
    }

    @Test fun sustainPedalAndOtherControllersAreIgnored() {
        feed(0xB0, 64, 127, 0xE0, 0, 64, 0xC0, 5, 0xD0, 30, 0x90, 60, 100)
        assertEquals(listOf("on:0:60:100"), events)
    }

    @Test fun oneDataByteMessagesDoNotSwallowNextNote() {
        feed(0xC0, 5, 0x90, 60, 100)
        assertEquals(listOf("on:0:60:100"), events)
    }

    @Test fun allNotesOffController() {
        feed(0xB2, 123, 0, 0xB2, 120, 0)
        assertEquals(listOf("alloff:2", "alloff:2"), events)
    }

    @Test fun offsetAndCountAreHonoured() {
        val data = byteArrayOf(0x7F, 0x90.toByte(), 60, 100, 0x7F, 0x7F)
        parser.feed(data, 1, 3)
        assertEquals(listOf("on:0:60:100"), events)
    }

    @Test fun resetDropsPartialMessage() {
        feed(0x90, 60)
        parser.reset()
        feed(100)
        assertEquals(emptyList<String>(), events)
    }
}
