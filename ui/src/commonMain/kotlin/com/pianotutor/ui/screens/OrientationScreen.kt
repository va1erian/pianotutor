package com.pianotutor.ui.screens

import com.pianotutor.engine.nowNanos
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pianotutor.content.LessonText
import com.pianotutor.content.Orientation
import com.pianotutor.engine.InputHub
import com.pianotutor.engine.KeyEvent
import com.pianotutor.music.Notes
import com.pianotutor.ui.AppServices
import com.pianotutor.ui.components.FingerHint
import com.pianotutor.ui.components.PianoKeyboard
import com.pianotutor.ui.components.keyboardRangeFor
import kotlinx.coroutines.delay

@Composable
fun OrientationScreen(services: AppServices, onBack: () -> Unit) {
    val synth = services.synth
    val steps = Orientation.steps
    val prefs by services.settings.prefs.collectAsStateWithLifecycle()
    val held by InputHub.held.collectAsStateWithLifecycle()
    val naming = prefs.noteNaming
    val latestPrefs by rememberUpdatedState(prefs)
    var index by rememberSaveable { mutableIntStateOf(0) }
    var showNames by rememberSaveable { mutableStateOf(prefs.showNoteNames) }
    var found by remember(index) { mutableStateOf(emptySet<Int>()) }
    var wrong by remember(index) { mutableStateOf(emptySet<Int>()) }
    var message by remember(index) { mutableStateOf("") }

    if (steps.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            ScreenTopBar("Keyboard tour", onBack)
            Text("No steps available.")
        }
        return
    }
    val safeIndex = index.coerceIn(0, steps.lastIndex)
    val step = steps[safeIndex]
    val prompt = step.prompt
    val complete = prompt == null || found.containsAll(prompt)
    val stepNow by rememberUpdatedState(step)

    LaunchedEffect(safeIndex) {
        InputHub.events.collect { e ->
            if (latestPrefs.echoPlayedNotes) {
                if (e.down) synth.noteOn(e.midi, e.velocity.coerceIn(1, 127)) else synth.noteOff(e.midi)
            }
            val target = stepNow.prompt
            if (!e.down || target == null) return@collect
            if (e.midi in target) {
                found = found + e.midi
                wrong = emptySet()
                message = if (found.containsAll(target)) "Well done!" else "Yes, that is ${Notes.name(e.midi)}. Keep going."
            } else {
                wrong = setOf(e.midi)
                message = "That was ${Notes.name(e.midi)}. Look at the highlighted keys and try again."
            }
        }
    }
    LaunchedEffect(wrong) { if (wrong.isNotEmpty()) { delay(600); wrong = emptySet() } }
    DisposableEffect(Unit) {
        onDispose {
            synth.allNotesOff()
            InputHub.clearHeld()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePadding = 12.dp
        val keyboardHeight = (maxHeight * 0.32f).coerceAtMost(280.dp)
        val allMidi = remember(steps) {
            (48..72).toSet() + steps.flatMap { it.highlightMidi + (it.prompt ?: emptySet()) }
        }
        val (low, high) = remember(maxWidth.value.toInt(), allMidi) {
            keyboardRangeFor(rangeLesson("orientation", allMidi), (maxWidth - sidePadding * 2).value)
        }

        Column(
            Modifier.fillMaxSize().padding(horizontal = sidePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ScreenTopBar("Keyboard tour", onBack) {
                Text("Step ${safeIndex + 1} of ${steps.size}", style = MaterialTheme.typography.titleMedium)
                PillToggle("Note names", showNames, { showNames = !showNames })
                MuteToggle(prefs.muted, { services.settings.update { it.copy(muted = !it.muted) } })
            }
            LinearProgressIndicator(
                progress = { (safeIndex + 1) / steps.size.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
            Card(Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(LessonText.render(step.title, naming), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(LessonText.render(step.text, naming), style = MaterialTheme.typography.titleMedium)
                        if (prompt != null) {
                            Text(
                                "Found ${found.size} of ${prompt.size}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (message.isNotBlank()) {
                            Text(message, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { index = safeIndex - 1 },
                            enabled = safeIndex > 0,
                            modifier = Modifier.heightIn(min = 56.dp),
                        ) { Text("Back") }
                        Row(Modifier.weight(1f)) {}
                        if (safeIndex < steps.lastIndex) {
                            Button(onClick = { index = safeIndex + 1 }, enabled = complete, modifier = Modifier.heightIn(min = 56.dp)) {
                                Text("Next")
                            }
                        } else {
                            Button(onClick = onBack, enabled = complete, modifier = Modifier.heightIn(min = 56.dp)) { Text("Finish") }
                        }
                    }
                }
            }
            PianoKeyboard(
                modifier = Modifier.fillMaxWidth().height(keyboardHeight),
                lowMidi = low,
                highMidi = high,
                pressed = held,
                expected = step.highlightMidi,
                wrong = wrong,
                fingerHints = emptyMap<Int, FingerHint>(),
                showNoteNames = showNames,
                showHands = false,
                onKeyDown = { InputHub.emit(KeyEvent(it, 90, true, nowNanos())) },
                onKeyUp = { InputHub.emit(KeyEvent(it, 0, false, nowNanos())) },
            )
        }
    }
}
