package com.pianotutor.ui.components

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianotutor.engine.Phase
import com.pianotutor.engine.SessionState
import com.pianotutor.engine.TargetStatus
import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.Notes
import com.pianotutor.ui.theme.AppColors

/** One target of the lesson as written on the staff (a note or a chord). */
internal data class ScoreGroup(
    val target: Int,
    val beat: Double,
    val duration: Double,
    val midis: List<Int>,      // ascending
    val hand: Hand,
    val chordLetterName: String?,
)

internal fun scoreGroupsOf(lesson: Lesson): List<ScoreGroup> {
    lesson.melody?.let { m ->
        return m.notes.mapIndexed { i, n -> ScoreGroup(i, n.startBeat, n.durationBeats, listOf(n.midi), n.hand, null) }
    }
    val c = lesson.chords ?: return emptyList()
    return c.steps.mapIndexed { i, s ->
        ScoreGroup(i, s.startBeat, s.durationBeats, s.chord.notes.sorted(), s.chord.hand,
            s.chord.name.takeIf { s.chord.notes.size > 1 }) // a lone bass note is not a chord
    }
}

internal fun inkFor(status: TargetStatus, hand: Hand, current: Boolean): Color = when {
    status == TargetStatus.HIT -> AppColors.InkCorrect
    status == TargetStatus.EARLY_OR_LATE -> AppColors.InkEarlyLate
    status == TargetStatus.MISSED -> AppColors.InkWrong.copy(alpha = 0.7f)
    status == TargetStatus.ACTIVE || current ->
        if (hand == Hand.RIGHT) AppColors.InkRightHand else AppColors.InkLeftHand
    else -> AppColors.Ink
}

private const val PAD_BEFORE_FIRST_NOTE = 0.9f

/**
 * Staff view: grand staff or single treble/bass staff depending on the lesson notes. Shows one "page"
 * of bars at a time and turns the page when the cursor reaches the end.
 */
@Composable
fun ScoreView(modifier: Modifier, state: SessionState, showNoteNames: Boolean) {
    val measurer = rememberTextMeasurer(cacheSize = 128)
    val kind = remember(state.lesson) { staffLayoutFor(state.lesson) }
    val groups = remember(state.lesson) { scoreGroupsOf(state.lesson) }
    val isChordLesson = state.lesson.chords != null
    val stepRange = remember(groups) {
        val steps = groups.flatMap { g -> g.midis.map { staffStep(it) } }
        if (steps.isEmpty()) 0 to 0 else steps.min() to steps.max()
    }

    Canvas(modifier) {
        drawRoundRect(AppColors.Paper, cornerRadius = CornerRadius(16.dp.toPx()), size = size)
        if (groups.isEmpty()) return@Canvas

        val geom = fitStaff(
            layout = kind,
            minStep = stepRange.first,
            maxStep = stepRange.second,
            topExtraRows = if (isChordLesson) 1.9f else 0.4f,
            bottomExtraRows = if (showNoteNames) 1.9f else if (kind == StaffLayout.TREBLE) 1.2f else 0.4f, // room for the clef tail
            heightPx = size.height,
            maxLineSpacingPx = 22.dp.toPx(),
        )
        val s = geom.s
        val grand = kind == StaffLayout.GRAND
        val staffLeft = s * (0.6f + if (grand) 1.2f else 0f)
        val right = size.width - s * 0.6f
        val noteLeft = staffLeft + s * 4.2f

        drawStaffLines(geom, staffLeft, right, AppColors.Ink)
        if (grand) drawBrace(geom, staffLeft - s * 0.2f, AppColors.Ink)
        if (kind != StaffLayout.BASS) drawTrebleClef(geom, staffLeft + s * 1.8f, AppColors.Ink)
        if (kind != StaffLayout.TREBLE) {

            drawBassClef(geom, staffLeft + s * 0.5f, AppColors.Ink)
        }

        // paging
        val lesson = state.lesson
        val bpb = lesson.beatsPerBar.coerceAtLeast(1)
        val total = lesson.totalBeats
        val area = right - noteLeft
        val maxBars = (area / (bpb * 2.6f * s)).toInt().coerceIn(1, 4)
        val bars = minOf(maxBars, ceil(total / bpb).toInt().coerceAtLeast(1))
        val beatsPerPage = bpb * bars
        val beat = state.currentBeat.coerceIn(0.0, maxOf(total - 1e-6, 0.0))
        val pageStart = floor(beat / beatsPerPage).toInt() * beatsPerPage
        val pad = s * PAD_BEFORE_FIRST_NOTE
        val ppb = (area - pad) / beatsPerPage
        fun xOf(b: Double): Float = noteLeft + pad + ((b - pageStart) * ppb).toFloat()

        // bar lines
        val barW = (s * 0.08f).coerceAtLeast(1f)
        for (k in 1..bars) {
            val x = if (k == bars) right else xOf((pageStart + k * bpb).toDouble()) - s * 0.6f
            drawLine(AppColors.Ink, Offset(x, geom.systemTopY), Offset(x, geom.systemBottomY), if (k == bars) barW * 2f else barW)
        }

        val running = state.phase == Phase.LISTEN || state.phase == Phase.FREE_PLAY || state.phase == Phase.TEMPO
        val onPage = groups.filter { it.beat >= pageStart - 1e-6 && it.beat < pageStart + beatsPerPage - 1e-6 }

        fun isCurrent(g: ScoreGroup): Boolean {
            val st = state.targets.getOrNull(g.target) ?: TargetStatus.PENDING
            return st == TargetStatus.ACTIVE ||
                (state.phase == Phase.FREE_PLAY && st == TargetStatus.PENDING &&
                    abs(g.beat - state.currentBeat) < 1e-6)
        }

        // cursor
        if (running) {
            for (g in onPage) if (isCurrent(g)) {
                val x = xOf(g.beat)
                drawRoundRect(
                    AppColors.Accent.copy(alpha = 0.28f),
                    Offset(x - s * 1.3f, geom.systemTopY - s * 1.2f),
                    Size(s * 2.6f, geom.systemBottomY - geom.systemTopY + s * 2.4f),
                    CornerRadius(s * 0.6f),
                )
            }
            if (state.phase != Phase.FREE_PLAY && beat >= pageStart) {
                val x = xOf(beat)
                drawLine(AppColors.InkRightHand, Offset(x, geom.systemTopY - s), Offset(x, geom.systemBottomY + s), s * 0.14f)
            }
        }

        // notes
        for (g in onPage) {
            val status = state.targets.getOrNull(g.target) ?: TargetStatus.PENDING
            val ink = inkFor(status, g.hand, isCurrent(g))
            val x = xOf(g.beat)
            val shape = noteShapeFor(g.duration)
            if (grand) {
                val hi = g.midis.filter { isTrebleNote(it) }
                val lo = g.midis.filter { !isTrebleNote(it) }
                drawNotePart(geom, hi, true, x, shape, ink)
                drawNotePart(geom, lo, false, x, shape, ink)
            } else {
                drawNotePart(geom, g.midis, kind == StaffLayout.TREBLE, x, shape, ink)
            }
            g.chordLetterName?.let { name ->
                drawCenteredText(measurer, Notes.chordName(name), x, geom.topY - s * 1.75f,
                    s * 1.0f, ink, FontWeight.Bold)
            }
            if (showNoteNames && g.midis.size <= 2) {
                val label = g.midis.joinToString(" ") { Notes.name(it, withOctave = false) }
                drawCenteredText(measurer, label, x, geom.bottomY + s * 0.15f, s * 0.85f, ink.copy(alpha = 0.9f), FontWeight.SemiBold)
            }
        }
    }
}


internal fun DrawScope.drawCenteredText(
    measurer: TextMeasurer,
    text: String,
    cx: Float,
    top: Float,
    fontPx: Float,
    color: Color,
    weight: FontWeight,
) {
    val sp = (fontPx / density / fontScale).sp
    val res = measurer.measure(text, TextStyle(color = color, fontSize = sp, fontWeight = weight))
    drawText(res, topLeft = Offset(cx - res.size.width / 2f, top))
}
