package com.pianotutor.ui.screens

import com.pianotutor.engine.nowNanos
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pianotutor.engine.DrillAnswer
import com.pianotutor.engine.InputHub
import com.pianotutor.engine.KeyEvent
import com.pianotutor.engine.NoteDrill
import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Melody
import com.pianotutor.music.NoteEvent
import com.pianotutor.music.Notes
import com.pianotutor.ui.AppServices
import com.pianotutor.ui.components.FingerHint
import com.pianotutor.ui.components.PianoKeyboard
import com.pianotutor.ui.components.SingleNoteStaff
import com.pianotutor.ui.components.keyboardRangeFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Builds a throw-away lesson only to ask [keyboardRangeFor] for a keyboard that shows [midis]. */
internal fun rangeLesson(id: String, midis: Collection<Int>): Lesson {
    val notes = (midis.ifEmpty { listOf(60) }).sorted().mapIndexed { i, m -> NoteEvent(m, i.toDouble(), 1.0, Hand.RIGHT) }
    return Lesson(
        id = id,
        kind = LessonKind.MELODY,
        title = id,
        goal = "",
        tips = emptyList(),
        handPositionHint = "",
        melody = Melody(id = id, title = id, bpm = 60, notes = notes),
    )
}

private data class Feedback(val text: String, val good: Boolean)

@Composable
fun DrillScreen(services: AppServices, onBack: () -> Unit) {
    val synth = services.synth
    val prefs by services.settings.prefs.collectAsStateWithLifecycle()
    val held by InputHub.held.collectAsStateWithLifecycle()
    val naming = prefs.noteNaming
    val latestPrefs by rememberUpdatedState(prefs)
    val scope = rememberCoroutineScope()
    var level by rememberSaveable { mutableIntStateOf(1) }
    var byName by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePadding = 12.dp
        val keyboardHeight = (maxHeight * 0.30f).coerceAtMost(260.dp)
        val fullPool = remember(level) { NoteDrill.poolFor(level) }
        val (low, high) = remember(level, maxWidth.value.toInt()) {
            keyboardRangeFor(rangeLesson("drill-$level", fullPool), (maxWidth - sidePadding * 2).value)
        }
        // Only ask for notes the on-screen keyboard can show, so the touch keyboard can always answer.
        val pool = remember(fullPool, low, high) { fullPool.filter { it in low..high }.ifEmpty { fullPool } }
        val drill = remember(level, pool) { NoteDrill(level, pool) }
        var st by remember(drill) { mutableStateOf(drill.state) }
        var feedback by remember(drill) { mutableStateOf<Feedback?>(null) }
        var wrongKeys by remember(drill) { mutableStateOf(emptySet<Int>()) }
        var okKeys by remember(drill) { mutableStateOf(emptySet<Int>()) }
        var elapsed by remember(drill) { mutableIntStateOf(0) }

        fun handle(answer: DrillAnswer, byNameAnswer: Boolean) {
            st = drill.state
            val expected = if (byNameAnswer) Notes.pitchClass(answer.expected) else Notes.name(answer.expected)
            if (answer.correct) {
                feedback = Feedback("Correct! $expected", good = true)
                okKeys = setOf(answer.expected)
                wrongKeys = emptySet()
            } else {
                val played = if (byNameAnswer) Notes.pitchClass(60 + answer.played) else Notes.name(answer.played)
                feedback = Feedback("You played $played, expected $expected. Try again.", good = false)
                if (!byNameAnswer) wrongKeys = setOf(answer.played)
            }
        }

        val byNameNow by rememberUpdatedState(byName)
        LaunchedEffect(drill) {
            InputHub.events.collect { e ->
                if (latestPrefs.echoPlayedNotes) {
                    if (e.down) synth.noteOn(e.midi, e.velocity.coerceIn(1, 127)) else synth.noteOff(e.midi)
                }
                if (!e.down) return@collect
                if (byNameNow) handle(drill.submitPitchClass(e.midi % 12), true)
                else handle(drill.submitKey(e.midi), false)
            }
        }
        LaunchedEffect(drill) {
            while (true) {
                delay(1000)
                elapsed++
            }
        }
        LaunchedEffect(wrongKeys) { if (wrongKeys.isNotEmpty()) { delay(600); wrongKeys = emptySet() } }
        LaunchedEffect(okKeys) { if (okKeys.isNotEmpty()) { delay(350); okKeys = emptySet() } }
        DisposableEffect(drill) {
            onDispose {
                synth.allNotesOff()
                InputHub.clearHeld()
                if (drill.state.answered > 0) services.progress.recordPractice(elapsed.toLong())
            }
        }

        Column(
            Modifier.fillMaxSize().padding(horizontal = sidePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScreenTopBar("Note reading", onBack) {
                PillToggle("Press the key", !byName, { byName = false })
                PillToggle("Name the note", byName, { byName = true })
                MuteToggle(prefs.muted, { services.settings.update { it.copy(muted = !it.muted) } })
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Level", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 4.dp))
                for (l in 1..NoteDrill.LEVEL_COUNT) PillToggle("$l", level == l, { level = l })
                Text(
                    NoteDrill.describe(level),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                    maxLines = 1,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Streak", "${st.streak}", Modifier.weight(1f))
                StatCard("Best streak", "${st.bestStreak}", Modifier.weight(1f))
                StatCard("Accuracy", "${st.accuracyPercent}%", Modifier.weight(1f))
                StatCard("Notes", "${st.answered}", Modifier.weight(1f))
                StatCard("Mistakes", "${st.mistakes}", Modifier.weight(1f))
                StatCard("Time", "${elapsed / 60}:${(elapsed % 60).toString().padStart(2, '0')}", Modifier.weight(1f))
            }

            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(Modifier.weight(1.4f).fillMaxHeight()) {
                    Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
                        SingleNoteStaff(Modifier.fillMaxSize(), st.current)
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val fb = feedback
                    Card(
                        Modifier.fillMaxWidth().weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = when {
                                fb == null -> MaterialTheme.colorScheme.surfaceVariant
                                fb.good -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.errorContainer
                            }
                        ),
                    ) {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            Text(
                                fb?.text ?: if (byName) "Which note is this? Tap its name." else "Play this note on the keyboard.",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val note = st.current
                                scope.launch {
                                    synth.noteOn(note, 90)
                                    delay(800)
                                    synth.noteOff(note)
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        ) { Text("Hear it") }
                        OutlinedButton(
                            onClick = {
                                val expected = Notes.name(st.current)
                                drill.skip()
                                st = drill.state
                                feedback = Feedback("It was $expected.", good = false)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        ) { Text("Skip") }
                    }
                }
            }

            if (byName) {
                NameButtons(
                    naming = naming,
                    withSharps = NoteDrill.includesSharps(level),
                    onPick = { pc -> handle(drill.submitPitchClass(pc), true) },
                    modifier = Modifier.fillMaxWidth().height(keyboardHeight),
                )
            } else {
                PianoKeyboard(
                    modifier = Modifier.fillMaxWidth().height(keyboardHeight),
                    lowMidi = low,
                    highMidi = high,
                    pressed = held,
                    expected = okKeys,
                    wrong = wrongKeys,
                    fingerHints = emptyMap<Int, FingerHint>(),
                    showNoteNames = prefs.showNoteNames,
                    showHands = false,
                    onKeyDown = { InputHub.emit(KeyEvent(it, 90, true, nowNanos())) },
                    onKeyUp = { InputHub.emit(KeyEvent(it, 0, false, nowNanos())) },
                )
            }
        }
    }
}

/** Answer buttons labelled in the learner's naming (C D E or Do Re Mi), naturals and optionally sharps. */
@Composable
private fun NameButtons(
    naming: com.pianotutor.music.NoteNaming,
    withSharps: Boolean,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val naturals = listOf(0, 2, 4, 5, 7, 9, 11)
    val sharps = listOf(1, 3, 6, 8, 10)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (withSharps) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (pc in sharps) NameButton(pc, naming, onPick, Modifier.weight(1f).fillMaxHeight(), dark = true)
            }
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (pc in naturals) NameButton(pc, naming, onPick, Modifier.weight(1f).fillMaxHeight(), dark = false)
        }
    }
}

@Composable
private fun NameButton(pc: Int, naming: com.pianotutor.music.NoteNaming, onPick: (Int) -> Unit, modifier: Modifier, dark: Boolean) {
    Button(
        onClick = { onPick(pc) },
        modifier = modifier.heightIn(min = 56.dp),
        colors = if (dark) ButtonDefaults.buttonColors(containerColor = Color(0xFF263238), contentColor = Color.White)
        else ButtonDefaults.buttonColors(containerColor = Color(0xFFF5F5F5), contentColor = Color(0xFF212121)),
    ) {
        Text(Notes.pitchClass(60 + pc, naming), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}
