package com.pianotutor.ui.components

import com.pianotutor.music.Notes

/** Fraction of the keyboard height covered by black keys. */
const val BLACK_KEY_HEIGHT_FRACTION = 0.62f

/** Black key width relative to a white key. */
const val BLACK_KEY_WIDTH_FRACTION = 0.62f

/**
 * Pure key geometry shared by [PianoKeyboard] and [PianoRollView] so both align pixel-perfect.
 * The range is normalised to start and end on white keys.
 */
class KeyLayout(lowMidi: Int, highMidi: Int, val widthPx: Float) {
    val low: Int = if (Notes.isBlack(lowMidi)) lowMidi - 1 else lowMidi
    val high: Int = if (Notes.isBlack(highMidi)) highMidi + 1 else maxOf(highMidi, low)

    /** whitesBefore[i] = number of white keys in [low, low+i). */
    private val whitesBefore = IntArray(high - low + 2).also { arr ->
        for (i in 0..(high - low)) arr[i + 1] = arr[i] + if (Notes.isBlack(low + i)) 0 else 1
    }
    private val whiteMidis: IntArray = (low..high).filter { !Notes.isBlack(it) }.toIntArray()

    val whiteCount: Int = whiteMidis.size
    val whiteWidth: Float = widthPx / whiteCount
    val blackWidth: Float = whiteWidth * BLACK_KEY_WIDTH_FRACTION

    fun contains(midi: Int) = midi in low..high

    /** Index of a white key among the white keys of the range (for a black key: the white key to its right). */
    fun whiteIndex(midi: Int): Int = whitesBefore[(midi - low).coerceIn(0, high - low)]

    fun whiteMidiAt(index: Int): Int = whiteMidis[index.coerceIn(0, whiteMidis.size - 1)]

    fun left(midi: Int): Float {
        val idx = whiteIndex(midi)
        return if (Notes.isBlack(midi)) idx * whiteWidth - blackWidth / 2f else idx * whiteWidth
    }

    fun width(midi: Int): Float = if (Notes.isBlack(midi)) blackWidth else whiteWidth

    fun centerX(midi: Int): Float = left(midi) + width(midi) / 2f

    /** Midi key under a point, black keys taking priority; null when outside the keyboard. */
    fun midiAt(x: Float, y: Float, heightPx: Float): Int? {
        if (x < 0f || x > widthPx || y < 0f || y > heightPx) return null
        val w = (x / whiteWidth).toInt().coerceIn(0, whiteCount - 1)
        if (y < heightPx * BLACK_KEY_HEIGHT_FRACTION) {
            val whiteMidi = whiteMidiAt(w)
            for (cand in intArrayOf(whiteMidi - 1, whiteMidi + 1)) {
                if (cand in low..high && Notes.isBlack(cand)) {
                    val l = left(cand)
                    if (x >= l && x < l + blackWidth) return cand
                }
            }
        }
        return whiteMidiAt(w)
    }
}

private val WHITE_OFFSET = intArrayOf(0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6)
private val WHITE_SEMITONES = intArrayOf(0, 2, 4, 5, 7, 9, 11)

/** Absolute white-key index (C-1 = 0). For a black key: the white key just below. */
fun whiteIndexFloor(midi: Int): Int = (midi / 12) * 7 + WHITE_OFFSET[midi % 12]

/** Absolute white-key index; for a black key the white key just above. */
fun whiteIndexCeil(midi: Int): Int = whiteIndexFloor(midi) + if (Notes.isBlack(midi)) 1 else 0

fun midiOfWhiteIndex(index: Int): Int = (index / 7) * 12 + WHITE_SEMITONES[index % 7]

private const val MIN_KEY_DP = 44f
private const val MAX_WHITE_KEYS = 36 // 61 keys have 36 white keys
private const val MIN_WHITE_KEYS = 14 // two octaves

/**
 * Keyboard range for a lesson: all lesson notes with a margin, as many white keys as fit
 * with at least ~44dp each, between 2 octaves and 61 keys. Starts and ends on white keys,
 * preferably starting on a C.
 */
fun keyboardRangeFor(lesson: com.pianotutor.music.Lesson, availableWidthDp: Float): Pair<Int, Int> {
    val midis = lesson.allMidi.ifEmpty { listOf(60) }
    val absMin = whiteIndexFloor(21)
    val absMax = whiteIndexFloor(108)
    val fit = (availableWidthDp / MIN_KEY_DP).toInt()
    var n = fit.coerceIn(MIN_WHITE_KEYS, MAX_WHITE_KEYS)
    val needLo = (whiteIndexFloor(midis.min()) - 1).coerceAtLeast(absMin)
    val needHi = (whiteIndexCeil(midis.max()) + 1).coerceAtMost(absMax)
    val need = needHi - needLo + 1
    if (need > n) n = need.coerceAtMost(MAX_WHITE_KEYS)
    val extra = n - need.coerceAtMost(n)
    val ideal = needLo - extra / 2
    val base = Math.floorDiv(ideal, 7) * 7
    var start = ideal
    var bestDist = Int.MAX_VALUE
    for (c in intArrayOf(base, base + 7)) {
        if (c <= needLo && c + n - 1 >= needHi) {
            val d = Math.abs(c - ideal)
            if (d < bestDist) { bestDist = d; start = c }
        }
    }
    start = start.coerceIn(absMin, absMax - n + 1)
    return midiOfWhiteIndex(start) to midiOfWhiteIndex(start + n - 1)
}
