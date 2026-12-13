package com.pianotutor.engine.midi

/** One note of a Standard MIDI File, in file ticks. */
data class SmfNote(val midi: Int, val startTick: Long, val endTick: Long)

/** A track (format 1) or one channel of a format 0 file, with only note data. */
data class SmfTrack(
    val index: Int,
    val name: String,
    val channels: Set<Int>,      // 0-based MIDI channels used (percussion channel 9 is never included)
    val notes: List<SmfNote>,    // sorted by startTick, then pitch
) {
    val noteCount: Int get() = notes.size
}

data class SmfFile(
    val format: Int,
    val ticksPerQuarter: Int,
    val tempoBpm: Double,        // first set-tempo event, 120 when absent
    val timeSigNumerator: Int,   // 4 when absent
    val timeSigDenominator: Int, // 4 when absent
    val tracks: List<SmfTrack>,  // only tracks that contain notes
    val warnings: List<String> = emptyList(),
)

sealed interface SmfResult {
    data class Success(val file: SmfFile) : SmfResult
    data class Error(val message: String) : SmfResult
}

/** Pure parser for Standard MIDI Files (format 0 and 1, PPQ division). Never throws on bad input. */
object SmfParser {
    private const val PERCUSSION_CHANNEL = 9

    fun parse(bytes: ByteArray): SmfResult = try {
        parseInternal(bytes)
    } catch (e: Exception) {
        SmfResult.Error("This file could not be read as a MIDI file.")
    }

    private class Reader(val data: ByteArray, var pos: Int, val end: Int) {
        fun remaining() = end - pos
        fun u8(): Int {
            if (pos >= end) throw Truncated()
            return data[pos++].toInt() and 0xFF
        }
        fun u16(): Int = (u8() shl 8) or u8()
        fun u32(): Long = (u16().toLong() shl 16) or u16().toLong()
        /** Variable-length quantity, at most 4 bytes. */
        fun vlq(): Long {
            var v = 0L
            repeat(4) {
                val b = u8()
                v = (v shl 7) or (b and 0x7F).toLong()
                if (b and 0x80 == 0) return v
            }
            throw Truncated()
        }
        fun skip(n: Long) {
            if (n > remaining()) { pos = end; throw Truncated() }
            pos += n.toInt()
        }
    }

    private class Truncated : RuntimeException()

    private class TrackData(
        val name: String?,
        val notes: List<Triple<Int, SmfNote, Int>>, // channel, note, order
        val tempoEvents: List<Pair<Long, Int>>,     // tick, microseconds per quarter
        val timeSigEvents: List<Triple<Long, Int, Int>>, // tick, numerator, denominator
        val truncated: Boolean,
    )

    private fun parseInternal(bytes: ByteArray): SmfResult {
        // Skip an optional RIFF/RMID wrapper by looking for the header chunk.
        var start = 0
        if (bytes.size >= 12 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "RIFF") {
            val idx = indexOfHeader(bytes)
            if (idx < 0) return SmfResult.Error("No MIDI header found in this file.")
            start = idx
        }
        if (bytes.size - start < 14) return SmfResult.Error("File is too short to be a MIDI file.")
        if (String(bytes, start, 4, Charsets.ISO_8859_1) != "MThd") return SmfResult.Error("Not a MIDI file (missing MThd header).")
        val head = Reader(bytes, start + 4, bytes.size)
        val headLen = head.u32()
        if (headLen < 6) return SmfResult.Error("Invalid MIDI header.")
        val format = head.u16()
        val trackCount = head.u16()
        val division = head.u16()
        if (format > 2) return SmfResult.Error("Unknown MIDI file format $format.")
        if (format == 2) return SmfResult.Error("MIDI format 2 (independent sequences) is not supported.")
        if (division and 0x8000 != 0) return SmfResult.Error("This file uses SMPTE timing, which is not supported. Use a file with beats-based (PPQ) timing.")
        if (division == 0) return SmfResult.Error("Invalid time division in MIDI header.")

        var pos = start + 8 + headLen.coerceAtMost(Int.MAX_VALUE.toLong() / 2).toInt()
        val warnings = mutableListOf<String>()
        val trackDatas = mutableListOf<TrackData>()
        var chunkIndex = 0
        while (pos + 8 <= bytes.size && trackDatas.size < 256) {
            val id = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val len = ((bytes[pos + 4].toLong() and 0xFF) shl 24) or ((bytes[pos + 5].toLong() and 0xFF) shl 16) or
                ((bytes[pos + 6].toLong() and 0xFF) shl 8) or (bytes[pos + 7].toLong() and 0xFF)
            val bodyStart = pos + 8
            val available = (bytes.size - bodyStart).toLong()
            val bodyEnd = bodyStart + minOf(len, available).toInt()
            if (id == "MTrk") {
                val td = parseTrack(Reader(bytes, bodyStart, bodyEnd))
                if (len > available || td.truncated) warnings += "Track ${chunkIndex + 1} is cut off; only the part that could be read is used."
                trackDatas += td
                chunkIndex++
            }
            if (len > available) break
            pos = bodyEnd
        }
        if (trackDatas.isEmpty()) return SmfResult.Error("No tracks found in this MIDI file.")
        if (trackDatas.size < trackCount) warnings += "The file declares $trackCount tracks but only ${trackDatas.size} were found."

        // Tempo / time signature: the earliest event in the whole file wins.
        val firstTempo = trackDatas.flatMap { it.tempoEvents }.minByOrNull { it.first }?.second
        val tempoBpm = if (firstTempo != null && firstTempo > 0) 60_000_000.0 / firstTempo else 120.0
        val firstSig = trackDatas.flatMap { it.timeSigEvents }.minByOrNull { it.first }
        val num = firstSig?.second?.takeIf { it in 1..64 } ?: 4
        val den = firstSig?.third?.takeIf { it in 1..64 } ?: 4

        val tracks = mutableListOf<SmfTrack>()
        trackDatas.forEachIndexed { i, td ->
            if (td.notes.isEmpty()) return@forEachIndexed
            val name = td.name?.trim().orEmpty()
            if (format == 0) {
                // A format 0 file holds everything in one track: split by channel to make it selectable.
                val byChannel = td.notes.groupBy { it.first }.toSortedMap()
                byChannel.forEach { (ch, list) ->
                    val label = if (name.isNotEmpty()) "$name (channel ${ch + 1})" else "Channel ${ch + 1}"
                    tracks += SmfTrack(tracks.size, label, setOf(ch), list.map { it.second }.sortedWith(NOTE_ORDER))
                }
            } else {
                tracks += SmfTrack(
                    index = i,
                    name = name.ifEmpty { "Track ${i + 1}" },
                    channels = td.notes.map { it.first }.toSortedSet(),
                    notes = td.notes.map { it.second }.sortedWith(NOTE_ORDER),
                )
            }
        }
        if (tracks.isEmpty()) return SmfResult.Error("This MIDI file contains no playable notes (percussion is ignored).")
        return SmfResult.Success(SmfFile(format, division, tempoBpm, num, den, tracks, warnings))
    }

    private val NOTE_ORDER = compareBy<SmfNote>({ it.startTick }, { it.midi })

    private fun indexOfHeader(b: ByteArray): Int {
        for (i in 0..b.size - 4) {
            if (b[i] == 'M'.code.toByte() && b[i + 1] == 'T'.code.toByte() && b[i + 2] == 'h'.code.toByte() && b[i + 3] == 'd'.code.toByte()) return i
        }
        return -1
    }

    private fun parseTrack(r: Reader): TrackData {
        var tick = 0L
        var running = 0
        var name: String? = null
        val notes = mutableListOf<Triple<Int, SmfNote, Int>>()
        val tempo = mutableListOf<Pair<Long, Int>>()
        val sigs = mutableListOf<Triple<Long, Int, Int>>()
        // Open notes per (channel, key): FIFO of start ticks.
        val open = HashMap<Int, ArrayDeque<Long>>()
        var truncated = false
        var order = 0
        try {
            loop@ while (r.remaining() > 0) {
                tick += r.vlq()
                var status = r.u8()
                var firstData = -1
                if (status < 0x80) {
                    if (running == 0) throw Truncated() // garbage: data byte with no status
                    firstData = status
                    status = running
                } else if (status < 0xF0) {
                    running = status
                }
                when {
                    status == 0xFF -> {
                        val type = r.u8()
                        val len = r.vlq()
                        if (len > r.remaining()) { r.skip(len) }
                        val start = r.pos
                        when (type) {
                            0x2F -> { r.skip(len); break@loop }
                            0x03 -> if (name == null) name = String(r.data, start, len.toInt(), Charsets.ISO_8859_1).filter { it >= ' ' }
                            0x51 -> if (len >= 3) tempo += tick to ((r.data[start].toInt() and 0xFF shl 16) or (r.data[start + 1].toInt() and 0xFF shl 8) or (r.data[start + 2].toInt() and 0xFF))
                            0x58 -> if (len >= 2) sigs += Triple(tick, r.data[start].toInt() and 0xFF, 1 shl (r.data[start + 1].toInt() and 0x1F).coerceAtMost(6))
                        }
                        r.skip(len)
                    }
                    status == 0xF0 || status == 0xF7 -> {
                        running = 0
                        r.skip(r.vlq())
                    }
                    status >= 0xF0 -> throw Truncated() // not valid inside a file
                    else -> {
                        val type = status and 0xF0
                        val ch = status and 0x0F
                        val d1 = if (firstData >= 0) firstData else r.u8()
                        val d2 = if (type == 0xC0 || type == 0xD0) 0 else r.u8()
                        if (ch == PERCUSSION_CHANNEL) continue@loop
                        if (type == 0x90 && d2 > 0) {
                            open.getOrPut(ch * 128 + d1) { ArrayDeque() }.addLast(tick)
                        } else if (type == 0x80 || type == 0x90) {
                            val q = open[ch * 128 + d1]
                            val s = q?.removeFirstOrNull()
                            if (s != null) notes += Triple(ch, SmfNote(d1, s, tick), order++)
                        }
                    }
                }
            }
        } catch (e: Truncated) {
            truncated = true
        }
        // Close notes left hanging at the last tick seen.
        open.forEach { (k, q) ->
            q.forEach { s -> notes += Triple(k / 128, SmfNote(k % 128, s, maxOf(tick, s)), order++) }
        }
        return TrackData(name, notes, tempo, sigs, truncated)
    }
}
