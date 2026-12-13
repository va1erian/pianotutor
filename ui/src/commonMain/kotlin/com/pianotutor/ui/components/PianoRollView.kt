package com.pianotutor.ui.components

import kotlin.math.ceil
import kotlin.math.floor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianotutor.engine.SessionState
import com.pianotutor.engine.TargetStatus
import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.Notes
import com.pianotutor.ui.theme.AppColors
import com.pianotutor.ui.theme.handColor

/** How many beats are visible above the keyboard. */
const val ROLL_LOOKAHEAD_BEATS = 6.0

/** One bar of the roll; [target] is the index into SessionState.targets. */
internal data class RollNote(
    val midi: Int,
    val start: Double,
    val duration: Double,
    val hand: Hand,
    val target: Int,
)

internal fun rollNotesOf(lesson: Lesson): List<RollNote> {
    lesson.melody?.let { m ->
        return m.notes.mapIndexed { i, n -> RollNote(n.midi, n.startBeat, n.durationBeats, n.hand, i) }
    }
    val c = lesson.chords ?: return emptyList()
    return c.steps.flatMapIndexed { i, s ->
        s.chord.notes.map { RollNote(it, s.startBeat, s.durationBeats, s.chord.hand, i) }
    }
}

/** Bar colour for a hand colour and a target status. */
internal fun rollBarColor(base: Color, status: TargetStatus): Color = when (status) {
    TargetStatus.PENDING -> base.copy(alpha = 0.92f)
    TargetStatus.ACTIVE -> lerp(base, Color.White, 0.25f)
    TargetStatus.HIT -> lerp(base, AppColors.Correct, 0.75f).copy(alpha = 0.85f)
    TargetStatus.EARLY_OR_LATE -> lerp(base, AppColors.EarlyLate, 0.7f).copy(alpha = 0.85f)
    TargetStatus.MISSED -> lerp(base, AppColors.Wrong, 0.6f).copy(alpha = 0.4f)
}

/**
 * Falling notes. The bottom edge is "now" (the keyboard top): a note starting at the playhead
 * touches the bottom. x geometry is the same [KeyLayout] as [PianoKeyboard].
 */
@Composable
fun PianoRollView(
    modifier: Modifier,
    state: SessionState,
    lowMidi: Int,
    highMidi: Int,
    showHands: Boolean,
) {
    val notes = remember(state.lesson) { rollNotesOf(state.lesson) }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val layout = KeyLayout(lowMidi, highMidi, size.width)
            val h = size.height
            val pxPerBeat = (h / ROLL_LOOKAHEAD_BEATS).toFloat()
            val now = state.currentBeat
            val minBar = 4.dp.toPx()
            val inset = 2.dp.toPx()
            val corner = (layout.whiteWidth * 0.18f).coerceIn(3f, 12f)

            fun yOf(beat: Double): Float = h - ((beat - now) * pxPerBeat).toFloat()

            drawRect(Brush.verticalGradient(listOf(Color(0xFF17110E), Color(0xFF2A211B))), size = size)

            // black-key columns are slightly darker; white key separators
            for (m in layout.low..layout.high) {
                if (Notes.isBlack(m)) {
                    drawRect(Color(0x22000000), Offset(layout.left(m), 0f), Size(layout.blackWidth, h))
                }
            }
            for (i in 1 until layout.whiteCount) {
                val x = i * layout.whiteWidth
                drawLine(Color(0x1FFFFFFF), Offset(x, 0f), Offset(x, h), 1f)
            }
            // octave (C) markers a bit stronger
            for (m in layout.low..layout.high) {
                if (m % 12 == 0 && m != layout.low) {
                    val x = layout.left(m)
                    drawLine(Color(0x33FFFFFF), Offset(x, 0f), Offset(x, h), 2f)
                }
            }

            // beat grid
            val bpb = state.lesson.beatsPerBar.coerceAtLeast(1)
            val firstBeat = floor(now).toInt()
            val lastBeat = ceil(now + ROLL_LOOKAHEAD_BEATS).toInt()
            for (b in firstBeat..lastBeat) {
                val y = yOf(b.toDouble())
                if (y < 0f || y > h) continue
                val barLine = b % bpb == 0
                drawLine(
                    if (barLine) Color(0x66FFFFFF) else Color(0x22FFFFFF),
                    Offset(0f, y), Offset(size.width, y), if (barLine) 2f else 1f,
                )
            }

            // notes
            clipRect(0f, 0f, size.width, h) {
                for (n in notes) {
                    val yBottom = yOf(n.start) - inset
                    val yTop = yOf(n.start + n.duration) + inset
                    if (yBottom < 0f || yTop > h) continue
                    val top = minOf(yTop, yBottom - minBar)
                    val status = state.targets.getOrNull(n.target) ?: TargetStatus.PENDING
                    val base = if (showHands) handColor(n.hand) else AppColors.Accent
                    val color = rollBarColor(base, status)
                    val x = layout.left(n.midi) + inset
                    val w = layout.width(n.midi) - 2 * inset
                    val tl = Offset(x, top)
                    val sz = Size(w, yBottom - top)
                    drawRoundRect(
                        Brush.verticalGradient(
                            listOf(lerp(color, Color.White, 0.18f), color),
                            startY = top, endY = yBottom,
                        ),
                        tl, sz, CornerRadius(corner, corner),
                    )
                    val outline = when (status) {
                        TargetStatus.ACTIVE -> Color.White.copy(alpha = 0.95f)
                        TargetStatus.HIT -> AppColors.Correct
                        TargetStatus.MISSED -> AppColors.Wrong.copy(alpha = 0.6f)
                        else -> Color.Black.copy(alpha = 0.25f)
                    }
                    drawRoundRect(outline, tl, sz, CornerRadius(corner, corner), style = Stroke(if (status == TargetStatus.ACTIVE) 3f else 1.5f))
                }
            }

            // "now" line right above the keyboard
            drawLine(AppColors.Accent.copy(alpha = 0.85f), Offset(0f, h - 1.5f), Offset(size.width, h - 1.5f), 3f)
        }
        if (state.countInBeats > 0) {
            Text(
                text = state.countInBeats.toString(),
                modifier = Modifier.align(Alignment.Center),
                fontSize = 120.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.Accent.copy(alpha = 0.9f),
            )
        }
    }
}
