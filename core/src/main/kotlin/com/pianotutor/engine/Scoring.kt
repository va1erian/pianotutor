package com.pianotutor.engine

import com.pianotutor.music.Lesson
import com.pianotutor.music.Notes
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Pure scoring rules shared by melody and chord sessions. */
object Scoring {
    const val PASS_PERCENT = 70
    const val DEFAULT_WINDOW_BEATS = 0.35

    /** Half-width of the on-time window (beats) for ViewPrefs.strictness: 0 easy, 1 normal, 2 strict. */
    fun windowForStrictness(strictness: Int): Double = when (strictness) {
        0 -> 0.5
        2 -> 0.2
        else -> DEFAULT_WINDOW_BEATS
    }
    /** Credit removed per stray (wrong) key press, so mashing the keyboard cannot score well. */
    const val WRONG_PENALTY = 0.25

    fun credit(status: TargetStatus): Double = when (status) {
        TargetStatus.HIT -> 1.0
        TargetStatus.EARLY_OR_LATE -> 0.5
        else -> 0.0
    }

    /** Weighted accuracy 0..100: hit = 1, early/late = 0.5, missed = 0, minus a penalty per wrong press. */
    fun accuracyPercent(statuses: Collection<TargetStatus>, wrongPresses: Int, denominator: Int = statuses.size): Int {
        if (denominator <= 0) return 0
        val credit = statuses.sumOf { credit(it) } - WRONG_PENALTY * wrongPresses
        return (credit.coerceAtLeast(0.0) * 100.0 / denominator).roundToInt().coerceIn(0, 100)
    }

    /** Slowest tempo a ladder rung may use, so the first rungs of slow lessons stay musical. */
    const val MIN_RUNG_BPM = 40.0

    /** Effective tempo of a rung: lessonBpm * percent, but never below [MIN_RUNG_BPM] (or the lesson's own tempo if lower). */
    fun rungBpm(lessonBpm: Int, percent: Int): Double =
        (lessonBpm * percent / 100.0).coerceAtLeast(minOf(MIN_RUNG_BPM, lessonBpm.toDouble())).coerceAtLeast(1.0)

    fun passed(accuracy: Int): Boolean = accuracy >= PASS_PERCENT

    /** Stars for a finished ladder (0 when the final rung was not passed). */
    fun stars(finalRungAccuracy: Int, finalRungPassed: Boolean): Int = when {
        !finalRungPassed -> 0
        finalRungAccuracy >= 90 -> 3
        finalRungAccuracy >= 80 -> 2
        else -> 1
    }

    /** HIT inside the window, EARLY_OR_LATE inside twice the window, otherwise null (no match). */
    fun classify(offsetBeats: Double, window: Double): TargetStatus? {
        val d = abs(offsetBeats)
        return when {
            d <= window -> TargetStatus.HIT
            d <= 2 * window -> TargetStatus.EARLY_OR_LATE
            else -> null
        }
    }
}

/** One target of a lesson: a single note (melody) or a whole chord (chord step). */
internal class Item(
    val start: Double,
    val duration: Double,
    val notes: List<Int>,
    val fingers: List<Int?> = emptyList(),
    val chordName: String? = null,
) {
    val end: Double get() = start + duration
    fun fingerFor(midi: Int): Int? = notes.indexOf(midi).takeIf { it >= 0 }?.let { fingers.getOrNull(it) }
}

private class DemoEvent(val beat: Double, val on: Boolean, val midi: Int)

/**
 * Shared state machine: INTRO -> LISTEN -> FREE_PLAY -> TEMPO (ladder) -> RESULT.
 * [setBased] = true for chords (all notes of the step must be held, any order); false for single notes,
 * where notes sharing a start beat form a group that must be played completely (any order).
 */
internal abstract class BasePracticeSession(
    protected val lesson: Lesson,
    private val synth: NoteSynth,
    private val clicks: ClickPlayer,
    private val items: List<Item>,
    private val setBased: Boolean,
) : PracticeSession {

    /** Half-width of the "on time" window in beats (early/late accepted up to twice this). */
    @Volatile override var timingWindowBeats: Double = Scoring.DEFAULT_WINDOW_BEATS
    /** When true the session sounds the player's keys through the synth. */
    @Volatile override var echoPlayerNotes: Boolean = true

    private val ladder: List<Int> = SessionState(lesson).tempoLadder
    private val beatsPerBar = lesson.beatsPerBar.coerceAtLeast(1)
    private val lessonEnd: Double = items.maxOfOrNull { it.end } ?: 0.0
    private val slots: List<List<Int>> = buildSlots()
    private val demo: List<DemoEvent> = items.flatMap { it.notes.flatMap { m -> listOf(DemoEvent(it.start, true, m), DemoEvent(it.end, false, m)) } }
        .sortedWith(compareBy<DemoEvent> { it.beat }.thenBy { if (it.on) 1 else 0 })

    private val _state = MutableStateFlow(SessionState(lesson, tempoLadder = ladder, targets = List(items.size) { TargetStatus.PENDING }))
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    private var phase = Phase.INTRO
    private var running = false
    private var stopped = false
    private var metronome = true
    private var lastTick: Long? = null
    private var beat = 0.0
    private var attempt = 1
    private var streak = 0
    private var message = ""
    private var passed = false
    private var stars = 0
    private var wrong: Set<Int> = emptySet()
    private var wrongSince = 0L
    private val held = HashSet<Int>()
    private val sounding = HashSet<Int>()
    private val status = Array(items.size) { TargetStatus.PENDING }
    private var returnTo: Phase? = null
    private var nextClick = 0

    // LISTEN
    private var demoIdx = 0
    // FREE_PLAY
    private var slotPos = 0
    private var slotConsecutiveMistakes = 0
    private var slotDirty = false
    private var fpDone = 0
    private var fpClean = 0
    // TEMPO
    private var rung = 0
    private var wrongPresses = 0
    private var rungEnd = 0.0

    init { publish() }

    private fun buildSlots(): List<List<Int>> {
        if (setBased) return items.indices.map { listOf(it) }
        val out = ArrayList<MutableList<Int>>()
        for (i in items.indices) {
            val last = out.lastOrNull()
            if (last != null && abs(items[last.first()].start - items[i].start) < 1e-6) last.add(i) else out.add(mutableListOf(i))
        }
        return out
    }

    // ---------------------------------------------------------------- public API

    @Synchronized override fun start() {
        if (phase != Phase.INTRO) return
        stopped = false
        attempt = 1
        returnTo = null
        beginListen()
    }

    @Synchronized override fun next() {
        stopped = false
        when (phase) {
            Phase.INTRO -> { attempt = 1; returnTo = null; beginListen() }
            Phase.LISTEN -> finishListen()
            Phase.FREE_PLAY -> if (passed) { attempt = 1; beginTempoRung(0) }
            Phase.TEMPO -> if (passed && rung < ladder.lastIndex) { attempt = 1; beginTempoRung(rung + 1) }
            Phase.RESULT -> Unit
        }
    }

    @Synchronized override fun retry() {
        stopped = false
        when (phase) {
            Phase.INTRO -> Unit
            Phase.LISTEN -> { returnTo = null; beginListen() }
            Phase.FREE_PLAY -> { attempt++; beginFreePlay() }
            Phase.TEMPO -> { attempt++; beginTempoRung(rung) }
            Phase.RESULT -> { attempt++; beginTempoRung(ladder.lastIndex) }
        }
    }

    @Synchronized override fun listenAgain() {
        stopped = false
        if (phase == Phase.FREE_PLAY || phase == Phase.TEMPO) returnTo = phase
        else if (phase == Phase.RESULT) returnTo = Phase.TEMPO // rung is still the last one; replay it afterwards
        else if (phase != Phase.LISTEN) returnTo = null
        beginListen()
    }

    @Synchronized override fun setMetronome(enabled: Boolean) { metronome = enabled }

    @Synchronized override fun stop() {
        stopped = true
        running = false
        sounding.clear()
        held.clear()
        synth.allNotesOff()
        publish()
    }

    @Synchronized override fun tick(nowNanos: Long) {
        if (stopped) return
        if (wrong.isNotEmpty() && nowNanos - wrongSince > WRONG_FLASH_NANOS) { wrong = emptySet(); publish() }
        if (!running) return
        val prev = lastTick
        lastTick = nowNanos
        val dt = if (prev == null) 0L else (nowNanos - prev).coerceIn(0L, MAX_DT_NANOS)
        beat += dt / nanosPerBeat()
        when (phase) {
            Phase.LISTEN -> tickListen()
            Phase.TEMPO -> tickTempo()
            else -> Unit
        }
        publish()
    }

    @Synchronized override fun onKey(e: KeyEvent) {
        if (stopped) return
        if (e.down) held.add(e.midi) else held.remove(e.midi)
        if (echoPlayerNotes) {
            if (e.down) synth.noteOn(e.midi, e.velocity.coerceIn(1, 127))
            else if (e.midi !in sounding) synth.noteOff(e.midi)
        }
        if (!e.down) {
            if (e.midi in wrong) { wrong = wrong - e.midi; publish() }
            return
        }
        if (!running) return
        when (phase) {
            Phase.FREE_PLAY -> freePlayDown(e.midi, e.timeNanos)
            Phase.TEMPO -> tempoDown(e)
            else -> Unit
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun nanosPerBeat(): Double {
        val percent = if (phase == Phase.TEMPO) ladder[rung] else 100
        return 60e9 / Scoring.rungBpm(lesson.bpm, percent)
    }

    private fun resetCommon(keepProgress: Boolean = false) {
        synth.allNotesOff()
        sounding.clear()
        held.clear()
        wrong = emptySet()
        lastTick = null
        stopped = false
        if (keepProgress) return
        streak = 0
        passed = false
        stars = 0
        status.fill(TargetStatus.PENDING)
    }

    private fun label(m: Int, others: Collection<Int>): String =
        if (others.any { it != m && Notes.pitchClass(it) == Notes.pitchClass(m) }) Notes.name(m, true) else Notes.name(m, false)

    private fun namesOf(notes: List<Int>, other: Collection<Int> = emptyList()): String =
        notes.joinToString(" + ") { label(it, notes + other) }

    private fun registerWrong(midi: Int, timeNanos: Long) {
        wrong = wrong + midi
        wrongSince = if (timeNanos > 0) timeNanos else (lastTick ?: 0L)
        streak = 0
    }

    private fun eventBeat(e: KeyEvent): Double {
        val lt = lastTick ?: return beat
        if (e.timeNanos <= 0) return beat
        val d = e.timeNanos - lt
        return if (kotlin.math.abs(d) <= MAX_DT_NANOS) beat + d / nanosPerBeat() else beat
    }

    private fun fireClicks(allowed: Boolean, upTo: Double) {
        while (nextClick <= beat + 1e-9 && nextClick.toDouble() < upTo) {
            if (allowed || nextClick < 0) clicks.click(Math.floorMod(nextClick, beatsPerBar) == 0)
            nextClick++
        }
    }

    // ---------------------------------------------------------------- LISTEN

    private fun beginListen() {
        resetCommon(keepProgress = returnTo == Phase.FREE_PLAY)
        phase = Phase.LISTEN
        running = true
        beat = 0.0
        demoIdx = 0
        nextClick = 0
        message = "Listen"
        publish()
    }

    private fun tickListen() {
        while (demoIdx < demo.size && demo[demoIdx].beat <= beat + 1e-9) {
            val ev = demo[demoIdx++]
            if (ev.on) { sounding.add(ev.midi); synth.noteOn(ev.midi, 90) } else { sounding.remove(ev.midi); synth.noteOff(ev.midi) }
        }
        if (metronome) fireClicks(true, lessonEnd)
        if (beat >= lessonEnd) finishListen()
    }

    private fun finishListen() {
        synth.allNotesOff()
        sounding.clear()
        val back = returnTo
        returnTo = null
        when (back) {
            Phase.TEMPO -> beginTempoRung(rung)
            Phase.FREE_PLAY -> resumeFreePlay()
            else -> { attempt = 1; beginFreePlay() }
        }
    }

    // ---------------------------------------------------------------- FREE_PLAY

    private fun beginFreePlay() {
        resetCommon()
        phase = Phase.FREE_PLAY
        running = true
        slotPos = 0
        fpDone = 0
        fpClean = 0
        enterSlot("Your turn!")
    }

    /** Back from a replayed demo: keep progress, just re-arm. */
    private fun resumeFreePlay() {
        lastTick = null
        phase = Phase.FREE_PLAY
        running = slotPos < slots.size
        held.clear()
        message = if (running) "Your turn!" else message
        publish()
    }

    private fun enterSlot(prefix: String) {
        slotConsecutiveMistakes = 0
        slotDirty = false
        if (slotPos >= slots.size) { finishFreePlay(); return }
        val chord = items[slots[slotPos].first()].chordName
        message = if (setBased && chord != null) Notes.chordName(chord) else prefix
        publish()
    }

    private fun finishFreePlay() {
        running = false
        passed = true
        message = "Well done!"
        publish()
    }

    private fun slotRemaining(): List<Int> {
        val slot = slots[slotPos]
        return if (setBased) items[slot.first()].notes.filter { it !in held }
        else slot.filter { status[it] == TargetStatus.PENDING }.map { items[it].notes[0] }
    }

    private fun freePlayDown(midi: Int, timeNanos: Long) {
        if (slotPos >= slots.size) return
        val slot = slots[slotPos]
        if (setBased) {
            val item = items[slot.first()]
            if (midi !in item.notes) { freePlayMistake(midi, timeNanos); return }
            slotConsecutiveMistakes = 0
            message = ""
            if (held.containsAll(item.notes)) completeSlot() else publish()
        } else {
            val idx = slot.firstOrNull { status[it] == TargetStatus.PENDING && items[it].notes[0] == midi }
            if (idx == null) {
                if (slot.any { status[it] == TargetStatus.HIT && items[it].notes[0] == midi }) return
                freePlayMistake(midi, timeNanos)
                return
            }
            status[idx] = TargetStatus.HIT
            slotConsecutiveMistakes = 0
            message = ""
            if (slot.all { status[it] == TargetStatus.HIT }) completeSlot() else publish()
        }
    }

    private fun freePlayMistake(midi: Int, timeNanos: Long) {
        registerWrong(midi, timeNanos)
        slotDirty = true
        slotConsecutiveMistakes++
        val expected = slotRemaining().ifEmpty { items[slots[slotPos].first()].notes }
        message = if (slotConsecutiveMistakes >= 2) {
            if (setBased) "Hint: hold ${namesOf(items[slots[slotPos].first()].notes)} together"
            else {
                val m = expected.first()
                val finger = items[slots[slotPos].first { items[it].notes[0] == m }].fingerFor(m)
                "Hint: play ${label(m, expected)}" + (if (finger != null) ", finger $finger" else "")
            }
        } else "Expected ${namesOf(expected, listOf(midi))}, you played ${label(midi, expected)}"
        publish()
    }

    private fun completeSlot() {
        val slot = slots[slotPos]
        for (i in slot) status[i] = TargetStatus.HIT
        fpDone += slot.size
        if (!slotDirty) fpClean += slot.size
        streak += slot.size
        wrong = emptySet()
        slotPos++
        enterSlot(if (streak % 5 == 0) "$streak in a row!" else "")
    }

    // ---------------------------------------------------------------- TEMPO

    private fun beginTempoRung(r: Int) {
        resetCommon()
        rung = r.coerceIn(0, ladder.lastIndex)
        phase = Phase.TEMPO
        running = true
        beat = -beatsPerBar.toDouble()
        nextClick = -beatsPerBar
        wrongPresses = 0
        val lastStart = items.maxOfOrNull { it.start } ?: 0.0
        rungEnd = maxOf(lessonEnd, lastStart + 2 * timingWindowBeats)
        message = "${ladder[rung]}% speed"
        publish()
    }

    private fun tickTempo() {
        val win = timingWindowBeats
        fireClicks(metronome, rungEnd)
        var missed: Item? = null
        for (i in items.indices) {
            if (status[i] == TargetStatus.PENDING && beat > items[i].start + win) {
                status[i] = TargetStatus.MISSED
                missed = items[i]
            }
        }
        if (missed != null) {
            streak = 0
            message = "Missed " + (missed.chordName?.let { Notes.chordName(it) } ?: namesOf(missed.notes))
        }
        if (beat >= rungEnd) finishRung()
    }

    private fun tempoDown(e: KeyEvent) {
        val t = eventBeat(e)
        val win = timingWindowBeats
        val nearby = items.indices.filter {
            e.midi in items[it].notes && status[it] in OPEN && abs(t - items[it].start) <= 2 * win
        }
        if (nearby.isEmpty()) {
            if (t < -2 * win) return // stray press during the count-in
            val upcoming = items.indices.firstOrNull { status[it] == TargetStatus.PENDING }
            if (upcoming != null && e.midi in items[upcoming].notes && t < items[upcoming].start) return // correct note, just early
            wrongPresses++
            registerWrong(e.midi, e.timeNanos)
            val next = items.indices.firstOrNull { status[it] == TargetStatus.PENDING }
            message = if (next != null && abs(t - items[next].start) <= 1.0) {
                "Expected ${namesOf(items[next].notes, listOf(e.midi))}, you played ${label(e.midi, items[next].notes)}"
            } else "Wrong note"
            publish()
            return
        }
        val candidates = if (setBased) nearby.filter { held.containsAll(items[it].notes) } else nearby
        val best = candidates.filter { abs(t - items[it].start) <= win }.minByOrNull { items[it].start }
            ?: candidates.minByOrNull { abs(t - items[it].start) }
            ?: run { publish(); return }
        val offset = t - items[best].start
        val cls = Scoring.classify(offset, win) ?: return
        status[best] = cls
        if (cls == TargetStatus.HIT) { streak++; message = "" } else message = if (offset < 0) "Early" else "Late"
        publish()
    }

    private fun finishRung() {
        for (i in items.indices) if (status[i] == TargetStatus.PENDING) status[i] = TargetStatus.MISSED
        running = false
        val acc = Scoring.accuracyPercent(status.toList(), wrongPresses)
        passed = Scoring.passed(acc)
        val last = rung == ladder.lastIndex
        if (passed && last) {
            stars = Scoring.stars(acc, true)
            phase = Phase.RESULT
            message = "Lesson complete!"
        } else if (passed) {
            message = "Passed $acc%! Next: ${ladder[rung + 1]}%"
        } else {
            message = "$acc% - need ${Scoring.PASS_PERCENT}%. Try again"
        }
        publish()
    }

    // ---------------------------------------------------------------- state

    private fun expectedNow(): Set<Int> = when (phase) {
        Phase.INTRO -> items.firstOrNull()?.let { f -> groupNotes(items.indexOf(f)) } ?: emptySet()
        Phase.LISTEN -> sounding.toSet()
        Phase.FREE_PLAY -> if (!running || slotPos >= slots.size) emptySet() else {
            val slot = slots[slotPos]
            if (setBased) items[slot.first()].notes.toSet()
            else slot.filter { status[it] == TargetStatus.PENDING }.map { items[it].notes[0] }.toSet()
        }
        Phase.TEMPO -> {
            val next = if (running) items.indices.firstOrNull { status[it] == TargetStatus.PENDING } else null
            if (next != null && (items[next].start - beat <= 1.0 || beat < 0)) groupNotes(next) else emptySet()
        }
        Phase.RESULT -> emptySet()
    }

    /** Notes of all items starting together with item [i]. */
    private fun groupNotes(i: Int): Set<Int> =
        items.filter { abs(it.start - items[i].start) < 1e-6 }.flatMap { it.notes }.toSet()

    private fun publish() {
        val win = timingWindowBeats
        val targets = items.indices.map { i ->
            when (phase) {
                Phase.LISTEN -> if (running && beat >= items[i].start && beat < items[i].end) TargetStatus.ACTIVE else TargetStatus.PENDING
                Phase.FREE_PLAY -> if (running && status[i] == TargetStatus.PENDING && slotPos < slots.size && i in slots[slotPos]) TargetStatus.ACTIVE else status[i]
                Phase.TEMPO -> if (running && status[i] == TargetStatus.PENDING && beat >= items[i].start - win) TargetStatus.ACTIVE else status[i]
                else -> status[i]
            }
        }
        val accuracy = when (phase) {
            Phase.FREE_PLAY -> if (fpDone == 0) 0 else (fpClean * 100.0 / fpDone).roundToInt()
            Phase.TEMPO, Phase.RESULT -> {
                val judged = status.filter { it != TargetStatus.PENDING }
                Scoring.accuracyPercent(judged, wrongPresses, judged.size.coerceAtLeast(if (wrongPresses > 0) 1 else 0))
            }
            else -> 0
        }
        val shownBeat = when (phase) {
            Phase.FREE_PLAY -> if (slotPos < slots.size) items[slots[slotPos].first()].start else lessonEnd
            else -> beat
        }
        val countIn = if (phase == Phase.TEMPO && running && beat < -1e-9) ceil(-beat - 1e-9).toInt().coerceIn(1, beatsPerBar) else 0
        _state.value = SessionState(
            lesson = lesson,
            phase = phase,
            tempoPercent = if (phase == Phase.TEMPO || phase == Phase.RESULT) ladder[rung] else 100,
            tempoLadder = ladder,
            running = running,
            currentBeat = shownBeat,
            targets = targets,
            expectedNow = expectedNow(),
            wrongNotes = wrong,
            countInBeats = countIn,
            accuracyPercent = accuracy,
            streak = streak,
            attempt = attempt,
            stars = stars,
            passedPhase = passed,
            message = message,
        )
    }

    private companion object {
        const val MAX_DT_NANOS = 250_000_000L
        const val WRONG_FLASH_NANOS = 700_000_000L
        val OPEN = setOf(TargetStatus.PENDING, TargetStatus.MISSED)
    }
}
