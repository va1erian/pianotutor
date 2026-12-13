package com.pianotutor.ui.components

import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.cos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextOverflow
import com.pianotutor.content.LessonText
import com.pianotutor.music.Notes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pianotutor.engine.MidiStatus
import com.pianotutor.engine.Phase
import com.pianotutor.engine.Scoring
import com.pianotutor.engine.SessionState
import com.pianotutor.ui.theme.AppColors

private fun phaseLabel(state: SessionState): String = when {
    state.countInBeats > 0 -> "Count-in ${state.countInBeats}"
    else -> when (state.phase) {
        Phase.INTRO -> "Ready"
        Phase.LISTEN -> "Listen"
        Phase.FREE_PLAY -> "Free play"
        Phase.TEMPO -> "Tempo ${state.tempoPercent}%"
        Phase.RESULT -> if (state.passedPhase) "Passed" else "Try again"
    }
}

private fun phaseColor(state: SessionState): Color = when (state.phase) {
    Phase.INTRO -> AppColors.OnSurfaceMuted
    Phase.LISTEN -> AppColors.LeftHand
    Phase.FREE_PLAY -> AppColors.Accent
    Phase.TEMPO -> AppColors.RightHand
    Phase.RESULT -> if (state.passedPhase) AppColors.Correct else AppColors.Wrong
}

/** Phase, tempo, accuracy, streak, stars, attempt, coaching message and MIDI device status. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusPanel(modifier: Modifier, state: SessionState, midi: MidiStatus) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 250.dp
            val pad = if (compact) 8.dp else 16.dp
            val gap = if (compact) 6.dp else 12.dp
            val title = LessonText.render(state.lesson.title, Notes.naming)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                if (!compact) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                ) {
                    PhaseChip(phaseLabel(state), phaseColor(state), compact)
                    StatTile("Accuracy", "${state.accuracyPercent}%", compact)
                    StatTile("Streak", state.streak.toString(), compact)
                    StatTile("Attempt", state.attempt.toString(), compact)
                    if (compact) StarRow(state.stars, 20.dp, Modifier.align(Alignment.CenterVertically))
                    if (!compact) {
                        val bpm = Scoring.rungBpm(state.lesson.bpm, state.tempoPercent).toInt()
                        StatTile("Speed", "${state.tempoPercent}% · $bpm bpm", false)
                    }
                }

                if (!compact) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StarRow(state.stars, 28.dp)
                        Text(
                            "Stars",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (state.message.isNotBlank()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = if (compact) 6.dp else 10.dp),
                    ) {
                        Text(state.message, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge)
                    }
                }

                MidiRow(midi)
            }
        }
    }
}

@Composable
private fun PhaseChip(text: String, color: Color, compact: Boolean) {
    Box(
        Modifier
            .height(if (compact) 36.dp else 48.dp)
            .background(color.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            .padding(horizontal = if (compact) 12.dp else 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatTile(label: String, value: String, compact: Boolean) {
    Column(
        Modifier
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .padding(horizontal = if (compact) 8.dp else 14.dp, vertical = if (compact) 2.dp else 6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MidiRow(midi: MidiStatus) {
    val text = when {
        !midi.supported -> "MIDI not supported – use on-screen keys"
        midi.connected && midi.deviceNames.isNotEmpty() -> midi.deviceNames.joinToString(", ")
        midi.connected -> "MIDI keyboard connected"
        else -> "No MIDI keyboard – use on-screen keys"
    }
    val ok = midi.supported && midi.connected
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(12.dp).background(if (ok) AppColors.Correct else AppColors.OnSurfaceMuted, CircleShape))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 0..3 stars drawn with paths (no font dependency). */
@Composable
fun StarRow(stars: Int, starSize: Dp, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (i in 0 until 3) {
            val filled = i < stars
            Canvas(Modifier.size(starSize)) {
                val path = starPath(size.width / 2f, size.height / 2f, size.minDimension / 2f, size.minDimension / 4.2f)
                drawPath(path, if (filled) AppColors.Accent else Color(0x33FFFFFF))
            }
        }
    }
}

private fun starPath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
    val p = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / 5
        val pt = Offset(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat())
        if (i == 0) p.moveTo(pt.x, pt.y) else p.lineTo(pt.x, pt.y)
    }
    p.close()
    return p
}
