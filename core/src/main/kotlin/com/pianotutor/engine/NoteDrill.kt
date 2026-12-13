package com.pianotutor.engine

import com.pianotutor.music.Notes
import kotlin.random.Random

/** Snapshot of a note-reading drill, rendered by the UI. */
data class DrillState(
    val current: Int,                 // midi note on the staff right now
    val answered: Int = 0,            // notes finished (answered correctly, possibly after mistakes)
    val firstTry: Int = 0,            // notes answered correctly at the first attempt
    val mistakes: Int = 0,            // total wrong answers
    val streak: Int = 0,              // consecutive notes answered correctly at the first attempt
    val bestStreak: Int = 0,
    val currentMissed: Boolean = false, // a wrong answer was already given for the current note
) {
    /** Share of notes found at the first try. */
    val accuracyPercent: Int get() = if (answered == 0) 0 else firstTry * 100 / answered
}

/** Result of one answer. [expected] is the midi note on the staff; [played] is a midi note (key answers) or a pitch class 0..11 (name answers). */
data class DrillAnswer(val correct: Boolean, val expected: Int, val played: Int)

/**
 * Pure logic of the note-reading drill: picks random notes from a level pool and checks answers.
 * The random source is injectable so behaviour is deterministic in tests.
 */
class NoteDrill(
    val level: Int,
    val pool: List<Int> = poolFor(level),
    private val random: Random = Random.Default,
) {
    init {
        require(pool.isNotEmpty()) { "pool must not be empty" }
    }

    var state: DrillState = DrillState(current = pick(previous = -1))
        private set

    val current: Int get() = state.current

    /** Answer by pressing a key: octave-exact. A wrong answer keeps the note; a right one moves on. */
    fun submitKey(playedMidi: Int): DrillAnswer = answer(playedMidi == state.current, playedMidi)

    /** Answer by naming the note: only the pitch class counts (0 = C/Do ... 11 = B/Si). */
    fun submitPitchClass(pitchClass: Int): DrillAnswer {
        val pc = ((pitchClass % 12) + 12) % 12
        return answer(pc == pitchClassOf(state.current), pc)
    }

    /** Gives up the current note (counts as a mistake) and shows another one. */
    fun skip() {
        val s = state
        state = s.copy(
            current = pick(s.current),
            answered = s.answered + 1,
            mistakes = if (s.currentMissed) s.mistakes else s.mistakes + 1,
            streak = 0,
            currentMissed = false,
        )
    }

    private fun answer(correct: Boolean, played: Int): DrillAnswer {
        val s = state
        val expected = s.current
        if (correct) {
            val clean = !s.currentMissed
            val streak = if (clean) s.streak + 1 else 0
            state = s.copy(
                current = pick(s.current),
                answered = s.answered + 1,
                firstTry = s.firstTry + if (clean) 1 else 0,
                streak = streak,
                bestStreak = maxOf(s.bestStreak, streak),
                currentMissed = false,
            )
        } else {
            state = s.copy(mistakes = s.mistakes + 1, streak = 0, currentMissed = true)
        }
        return DrillAnswer(correct, expected, played)
    }

    private fun pick(previous: Int): Int {
        val others = pool.filter { it != previous }
        return if (others.isEmpty()) pool[0] else others[random.nextInt(others.size)]
    }

    companion object {
        const val LEVEL_COUNT = 5

        private fun pitchClassOf(midi: Int) = ((midi % 12) + 12) % 12
        private fun naturals(low: Int, high: Int) = (low..high).filter { !Notes.isBlack(it) }

        /** Notes asked at [level] (1..5), as midi numbers. */
        fun poolFor(level: Int): List<Int> = when (level.coerceIn(1, LEVEL_COUNT)) {
            1 -> naturals(60, 67)            // middle C and the next four white keys, treble clef
            2 -> naturals(64, 77)            // the five lines and four spaces of the treble staff
            3 -> naturals(43, 57)            // the five lines and four spaces of the bass staff
            4 -> naturals(36, 84)            // both staves including ledger lines
            else -> (36..84).toList()        // as level 4 plus sharps
        }

        fun includesSharps(level: Int): Boolean = level >= LEVEL_COUNT

        /** Short description of a level (contains no note names, so it needs no naming conversion). */
        fun describe(level: Int): String = when (level.coerceIn(1, LEVEL_COUNT)) {
            1 -> "Five notes up from the middle of the keyboard (treble clef)"
            2 -> "The whole treble staff"
            3 -> "The bass staff (bass clef)"
            4 -> "Both staves, with ledger lines"
            else -> "Both staves with ledger lines and sharps"
        }
    }
}
