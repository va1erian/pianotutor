package com.pianotutor.engine

import com.pianotutor.engine.midi.SmfParser
import com.pianotutor.engine.midi.SmfResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Helpers to build SMF byte arrays; shared with the importer tests. */
object SmfBuilder {
    fun vlq(v: Int): List<Int> {
        var x = v
        val parts = mutableListOf(x and 0x7F)
        x = x shr 7
        while (x > 0) { parts += (x and 0x7F) or 0x80; x = x shr 7 }
        return parts.reversed()
    }
    fun be16(v: Int) = listOf((v shr 8) and 0xFF, v and 0xFF)
    fun be32(v: Int) = listOf((v shr 24) and 0xFF, (v shr 16) and 0xFF, (v shr 8) and 0xFF, v and 0xFF)
    fun track(vararg events: List<Int>): List<Int> {
        val body = events.flatMap { it } + listOf(0, 0xFF, 0x2F, 0)
        return "MTrk".map { it.code } + be32(body.size) + body
    }
    fun ev(delta: Int, vararg bytes: Int): List<Int> = vlq(delta) + bytes.toList()
    fun name(s: String): List<Int> = ev(0, 0xFF, 0x03, s.length, *s.map { it.code }.toIntArray())
    fun tempo(bpm: Int): List<Int> { val us = 60_000_000 / bpm; return ev(0, 0xFF, 0x51, 3, (us shr 16) and 0xFF, (us shr 8) and 0xFF, us and 0xFF) }
    fun timeSig(n: Int, d: Int): List<Int> = ev(0, 0xFF, 0x58, 4, n, d, 24, 8)
    fun noteOn(delta: Int, ch: Int, key: Int, vel: Int = 90) = ev(delta, 0x90 or ch, key, vel)
    fun noteOff(delta: Int, ch: Int, key: Int) = ev(delta, 0x80 or ch, key, 0)
    fun file(format: Int, division: Int, vararg tracks: List<Int>): ByteArray {
        val all = "MThd".map { it.code } + be32(6) + be16(format) + be16(tracks.size) + be16(division) + tracks.flatMap { it }
        return ByteArray(all.size) { all[it].toByte() }
    }
}

class SmfParserTest {
    private fun ok(b: ByteArray) = (SmfParser.parse(b) as SmfResult.Success).file

    @Test fun format1TracksTempoAndNames() {
        val b = SmfBuilder
        val bytes = b.file(
            1, 96,
            b.track(b.tempo(90), b.timeSig(3, 2)),
            b.track(b.name("Lead"), b.noteOn(0, 0, 60), b.noteOff(96, 0, 60), b.noteOn(0, 0, 62), b.noteOff(48, 0, 62)),
            b.track(b.name("Bass"), b.noteOn(0, 1, 40), b.noteOff(192, 1, 40)),
        )
        val f = ok(bytes)
        assertEquals(1, f.format)
        assertEquals(96, f.ticksPerQuarter)
        assertEquals(90.0, f.tempoBpm, 0.01)
        assertEquals(3, f.timeSigNumerator)
        assertEquals(4, f.timeSigDenominator)
        assertEquals(2, f.tracks.size) // conductor track has no notes
        assertEquals("Lead", f.tracks[0].name)
        assertEquals(2, f.tracks[0].noteCount)
        assertEquals(setOf(0), f.tracks[0].channels)
        assertEquals(96L, f.tracks[0].notes[1].startTick)
        assertEquals(144L, f.tracks[0].notes[1].endTick)
        assertEquals("Bass", f.tracks[1].name)
    }

    @Test fun defaultsWhenNoMetaEvents() {
        val b = SmfBuilder
        val f = ok(b.file(0, 480, b.track(b.noteOn(0, 0, 60), b.noteOff(480, 0, 60))))
        assertEquals(120.0, f.tempoBpm, 0.0)
        assertEquals(4, f.timeSigNumerator)
    }

    @Test fun format0IsSplitByChannelAndPercussionIgnored() {
        val b = SmfBuilder
        val f = ok(
            b.file(
                0, 96,
                b.track(
                    b.noteOn(0, 0, 60), b.noteOn(0, 2, 48), b.noteOn(0, 9, 36),
                    b.noteOff(96, 0, 60), b.noteOff(0, 2, 48), b.noteOff(0, 9, 36),
                ),
            )
        )
        assertEquals(2, f.tracks.size)
        assertEquals(setOf(0), f.tracks[0].channels)
        assertEquals(setOf(2), f.tracks[1].channels)
    }

    @Test fun runningStatusAndVelocityZeroNoteOff() {
        val b = SmfBuilder
        // 0x90 60 90 | running: delta 48, 62 90 | delta 48 60 0 | delta 0 62 0 (all vel0 off via running status)
        val events = b.ev(0, 0x90, 60, 90) + b.ev(48, 62, 90) + b.ev(48, 60, 0) + b.ev(0, 62, 0)
        val f = ok(b.file(0, 96, b.track(events)))
        val notes = f.tracks[0].notes
        assertEquals(2, notes.size)
        assertEquals(60, notes[0].midi); assertEquals(0L, notes[0].startTick); assertEquals(96L, notes[0].endTick)
        assertEquals(62, notes[1].midi); assertEquals(48L, notes[1].startTick); assertEquals(96L, notes[1].endTick)
    }

    @Test fun multiByteVariableLengthDelta() {
        val b = SmfBuilder
        val f = ok(b.file(0, 96, b.track(b.noteOn(0, 0, 60), b.noteOff(300, 0, 60))))
        assertEquals(300L, f.tracks[0].notes[0].endTick)
    }

    @Test fun otherEventsAreIgnored() {
        val b = SmfBuilder
        val events = b.ev(0, 0xC0, 5) + b.ev(0, 0xB0, 7, 100) + b.ev(0, 0xE0, 0, 64) + b.ev(0, 0xF0, 3, 1, 2, 0xF7) +
            b.noteOn(0, 0, 65) + b.ev(0, 0xD0, 10) + b.noteOff(10, 0, 65)
        val f = ok(b.file(0, 96, b.track(events)))
        assertEquals(1, f.tracks[0].noteCount)
    }

    @Test fun smpteDivisionRejected() {
        val b = SmfBuilder
        val r = SmfParser.parse(b.file(0, 0xE728, b.track(b.noteOn(0, 0, 60), b.noteOff(10, 0, 60))))
        assertTrue(r is SmfResult.Error)
        assertTrue((r as SmfResult.Error).message.contains("SMPTE"))
    }

    @Test fun truncatedMidTrackKeepsWhatWasRead() {
        val b = SmfBuilder
        val full = b.file(0, 96, b.track(b.noteOn(0, 0, 60), b.noteOff(96, 0, 60), b.noteOn(0, 0, 62), b.noteOff(96, 0, 62)))
        val cut = full.copyOf(full.size - 9) // chops into the last events
        val r = SmfParser.parse(cut) as SmfResult.Success
        assertTrue(r.file.tracks[0].noteCount >= 1)
        assertTrue(r.file.warnings.isNotEmpty())
    }

    @Test fun garbageAndTruncatedHeaderGiveErrors() {
        assertTrue(SmfParser.parse(ByteArray(0)) is SmfResult.Error)
        assertTrue(SmfParser.parse(ByteArray(40) { 0x55 }) is SmfResult.Error)
        val b = SmfBuilder
        val full = b.file(0, 96, b.track(b.noteOn(0, 0, 60), b.noteOff(96, 0, 60)))
        assertTrue(SmfParser.parse(full.copyOf(10)) is SmfResult.Error)
        assertTrue(SmfParser.parse(full.copyOf(16)) is SmfResult.Error) // header ok, no notes
    }

    @Test fun randomBytesNeverCrash() {
        val rnd = java.util.Random(7)
        val b = SmfBuilder
        val base = b.file(1, 96, b.track(b.tempo(100)), b.track(b.noteOn(0, 0, 60), b.noteOff(96, 0, 60)))
        repeat(500) {
            val copy = base.copyOf()
            repeat(4) { copy[rnd.nextInt(copy.size)] = rnd.nextInt(256).toByte() }
            SmfParser.parse(copy) // must not throw
        }
    }
}
