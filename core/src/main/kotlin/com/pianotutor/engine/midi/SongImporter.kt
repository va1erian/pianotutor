package com.pianotutor.engine.midi

import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Melody
import com.pianotutor.music.NoteEvent
import com.pianotutor.music.Notes
import kotlin.math.abs

enum class ImportMode(val code: String) {
    /** Skyline: only the highest note at each onset, right hand, strictly one note at a time. */
    MELODY_ONLY("m"),
    /** Notes below middle C go to the left hand, the rest to the right; at most 2 simultaneous notes per hand. */
    BOTH_HANDS("b"),
}

data class ImportOptions(
    val trackIndices: Set<Int>,
    val mode: ImportMode = ImportMode.MELODY_ONLY,
    val name: String? = null,
    val maxBeats: Int = 64,
    val maxNotes: Int = 400,
)

data class ImportedSong(
    val lesson: Lesson,
    val noteCount: Int,
    val bars: Int,
    val bpm: Int,
    val warnings: List<String>,
)

sealed interface ImportOutcome {
    data class Success(val song: ImportedSong) : ImportOutcome
    data class Failure(val message: String) : ImportOutcome
}

/** Pure conversion of a parsed MIDI file into a playable melody [Lesson]. */
object SongImporter {
    const val MIN_MIDI = 36
    const val MAX_MIDI = 96
    private const val SPLIT = 60          // below middle C -> left hand
    private const val GRID = 4            // grid steps per beat (1/4 beat)
    private const val MAX_POLY = 2

    /** Stable 64-bit FNV-1a hash of the file bytes, as 16 hex digits. */
    fun hashBytes(bytes: ByteArray): String {
        var h = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
        for (b in bytes) {
            h = h xor (b.toLong() and 0xFF)
            h *= 0x100000001b3L
        }
        return java.lang.Long.toHexString(h).padStart(16, '0')
    }

    /** Lesson id for a file hash and options (same inputs always give the same id). */
    fun lessonId(fileHash: String, options: ImportOptions): String {
        var mask = 0L
        options.trackIndices.forEach { if (it in 0..62) mask = mask or (1L shl it) }
        return "imp-$fileHash-${options.mode.code}-${java.lang.Long.toHexString(mask)}"
    }

    private class N(var midi: Int, val start: Int, var dur: Int, val hand: Hand) { val end get() = start + dur }

    fun import(file: SmfFile, fileHash: String, options: ImportOptions, fallbackName: String? = null): ImportOutcome {
        val warnings = mutableListOf<String>()
        val tracks = file.tracks.filter { it.index in options.trackIndices }
        if (tracks.isEmpty()) return ImportOutcome.Failure("Select at least one track.")
        val div = file.ticksPerQuarter.toLong()

        fun grid(tick: Long): Int = ((tick * GRID * 2 + div) / (2 * div)).coerceAtMost(Int.MAX_VALUE.toLong() / 4).toInt()

        // 1. Quantize.
        val raw = ArrayList<N>()
        for (t in tracks) for (n in t.notes) {
            val s = grid(n.startTick)
            val d = maxOf(1, grid(n.endTick) - s)
            raw += N(n.midi, s, d, if (options.mode == ImportMode.BOTH_HANDS && n.midi < SPLIT) Hand.LEFT else Hand.RIGHT)
        }
        if (raw.isEmpty()) return ImportOutcome.Failure("The selected tracks contain no notes.")

        // 2. Voice reduction.
        var notes: List<N> = if (options.mode == ImportMode.MELODY_ONLY) skyline(raw) else {
            reduceHand(raw.filter { it.hand == Hand.RIGHT }, Hand.RIGHT) + reduceHand(raw.filter { it.hand == Hand.LEFT }, Hand.LEFT)
        }
        notes = notes.sortedWith(compareBy({ it.start }, { it.midi }))

        val bpb = beatsPerBar(file.timeSigNumerator, file.timeSigDenominator)
        val barSteps = bpb * GRID

        // 3. Drop leading empty bars.
        val lead = (notes.first().start / barSteps) * barSteps
        val shifted = if (lead > 0) notes.map { N(it.midi, it.start - lead, it.dur, it.hand) } else notes

        // 4. Limit length at a bar line.
        var limitBars = maxOf(1, options.maxBeats / bpb)
        var kept = shifted
        val totalBarsRaw = (shifted.maxOf { it.end } + barSteps - 1) / barSteps
        var cut = false
        if (totalBarsRaw > limitBars) cut = true
        kept = kept.filter { it.start < limitBars * barSteps }
        if (kept.size > options.maxNotes) {
            cut = true
            var bars = limitBars
            while (bars > 1 && kept.count { it.start < bars * barSteps } > options.maxNotes) bars--
            limitBars = bars
            kept = kept.filter { it.start < limitBars * barSteps }
            if (kept.size > options.maxNotes) kept = kept.take(options.maxNotes)
        }
        val limitSteps = limitBars * barSteps
        if (cut) {
            kept = kept.map { if (it.end > limitSteps) N(it.midi, it.start, limitSteps - it.start, it.hand) else it }
        }
        val barsUsed = ((kept.maxOf { it.end } + barSteps - 1) / barSteps).coerceAtLeast(1)
        if (cut) warnings += "Trimmed to the first $barsUsed bar${if (barsUsed == 1) "" else "s"} (${kept.size} notes)."

        // 5. Octave transposition for the whole piece, then fold stragglers.
        val shiftOct = bestOctaveShift(kept.map { it.midi })
        var folded = 0
        val finalNotes = kept.map { n ->
            var m = n.midi + shiftOct
            if (m < MIN_MIDI || m > MAX_MIDI) {
                folded++
                while (m < MIN_MIDI) m += 12
                while (m > MAX_MIDI) m -= 12
            }
            NoteEvent(m, n.start / GRID.toDouble(), n.dur / GRID.toDouble(), n.hand, null)
        }.sortedWith(compareBy({ it.startBeat }, { it.midi }))
        if (shiftOct != 0) {
            val oct = abs(shiftOct) / 12
            warnings += "Transposed $oct octave${if (oct == 1) "" else "s"} ${if (shiftOct < 0) "down" else "up"} to fit the keyboard."
        }
        if (folded > 0) warnings += "$folded note${if (folded == 1) " was" else "s were"} outside the playable range and moved by octaves."

        // 6. Tempo.
        val rawBpm = Math.round(file.tempoBpm).toInt()
        val bpm = rawBpm.coerceIn(40, 200)
        if (bpm != rawBpm) warnings += "Original tempo $rawBpm bpm was adjusted to $bpm bpm."

        val title = options.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: tracks.firstOrNull { it.name.isNotBlank() && !it.name.matches(Regex("Track \\d+|Channel \\d+")) }?.name?.trim()
            ?: fallbackName?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Imported song"
        val cleanTitle = title.take(60)

        val rh = finalNotes.filter { it.hand == Hand.RIGHT }
        val lh = finalNotes.filter { it.hand == Hand.LEFT }
        val hint = buildString {
            if (rh.isNotEmpty()) append("Right hand: place your thumb near {${token(rh.first().midi)}}, the first note.")
            if (lh.isNotEmpty()) {
                if (isNotEmpty()) append(' ')
                append("Left hand: start near {${token(lh.first().midi)}}.")
            }
        }
        val tips = buildList {
            add("Listen to the whole song once, then try a few bars at a time.")
            add("Start slowly with the tempo ladder and speed up when it feels easy.")
            if (options.mode == ImportMode.BOTH_HANDS) add("Practise each hand on its own first, then play them together.")
            add("Imported songs are simplified: some notes were left out so it is easier to play.")
        }
        val lesson = Lesson(
            id = lessonId(fileHash, options),
            kind = LessonKind.MELODY,
            title = cleanTitle,
            goal = "Learn this song you imported: listen, then play it slowly and speed up",
            tips = tips,
            handPositionHint = hint,
            melody = Melody(
                id = lessonId(fileHash, options),
                title = cleanTitle,
                bpm = bpm,
                beatsPerBar = bpb,
                notes = finalNotes,
                keyName = "",
            ),
        )
        return ImportOutcome.Success(ImportedSong(lesson, finalNotes.size, barsUsed, bpm, warnings))
    }

    private fun token(midi: Int): String = Notes.name(midi, true, com.pianotutor.music.NoteNaming.LETTERS)

    fun beatsPerBar(num: Int, den: Int): Int {
        val v = if (den > 0 && (num * 4) % den == 0) num * 4 / den else num
        return v.coerceIn(1, 12)
    }

    /** Keep only the highest pitch per onset and cut notes so that none overlaps the next. */
    private fun skyline(raw: List<N>): List<N> {
        val top = raw.groupBy { it.start }.toSortedMap().values.map { g -> g.maxByOrNull { it.midi }!! }
        return top.mapIndexed { i, n ->
            val next = top.getOrNull(i + 1)?.start ?: Int.MAX_VALUE
            N(n.midi, n.start, minOf(n.dur, next - n.start), Hand.RIGHT)
        }
    }

    /** At most [MAX_POLY] sounding notes: drop the lowest (RH) / highest (LH); held notes are shortened. */
    private fun reduceHand(list: List<N>, hand: Hand): List<N> {
        val worse = if (hand == Hand.RIGHT) compareBy<N> { it.midi } else compareByDescending<N> { it.midi }
        val out = ArrayList<N>()
        val active = ArrayList<N>()
        for ((s, group) in list.groupBy { it.start }.toSortedMap()) {
            // Newly sounding notes: unique pitches, keep the best MAX_POLY.
            val fresh = group.distinctBy { it.midi }.sortedWith(worse).takeLast(MAX_POLY).map { N(it.midi, it.start, it.dur, hand) }
            active.removeAll { it.end <= s }
            // A held note of the same pitch is re-struck: end the old one.
            active.filter { a -> fresh.any { it.midi == a.midi } }.forEach { it.dur = s - it.start }
            active.removeAll { it.end <= s }
            // Shorten the worst held notes until at most MAX_POLY sound together.
            while (active.size + fresh.size > MAX_POLY && active.isNotEmpty()) {
                val victim = active.minWithOrNull(worse)!!
                victim.dur = s - victim.start
                active.remove(victim)
            }
            out += fresh
            active += fresh
        }
        return out
    }

    /** Octave shift (multiple of 12) with the fewest notes outside 36..96, preferring the smallest move. */
    private fun bestOctaveShift(pitches: List<Int>): Int {
        var best = 0
        var bestOut = Int.MAX_VALUE
        for (k in listOf(0, -12, 12, -24, 24, -36, 36, -48, 48, -60, 60)) {
            val outside = pitches.count { it + k < MIN_MIDI || it + k > MAX_MIDI }
            if (outside < bestOut) { bestOut = outside; best = k }
            if (outside == 0) break
        }
        return best
    }
}
