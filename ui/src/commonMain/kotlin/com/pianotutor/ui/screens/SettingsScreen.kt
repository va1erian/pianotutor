package com.pianotutor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pianotutor.data.ViewPrefs
import com.pianotutor.music.NoteNaming
import com.pianotutor.music.Notes
import com.pianotutor.ui.AppServices

private val WhiteKeys = listOf(60, 62, 64, 65, 67, 69, 71)

@Composable
fun SettingsScreen(services: AppServices, onBack: () -> Unit) {
    val prefs by services.settings.prefs.collectAsStateWithLifecycle()
    val midi by services.midi.status.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    fun change(t: (ViewPrefs) -> ViewPrefs) = services.settings.update(t)

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ScreenTopBar("Settings", onBack)
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Left column: what is shown.
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionLabel("Note names")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NamingOption(NoteNaming.LETTERS, "Letters", prefs.noteNaming == NoteNaming.LETTERS, Modifier.weight(1f)) {
                        change { it.copy(noteNaming = NoteNaming.LETTERS) }
                    }
                    NamingOption(NoteNaming.SOLFEGE, "Solfege", prefs.noteNaming == NoteNaming.SOLFEGE, Modifier.weight(1f)) {
                        change { it.copy(noteNaming = NoteNaming.SOLFEGE) }
                    }
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Example", style = MaterialTheme.typography.labelLarge)
                        Text(
                            WhiteKeys.joinToString("  ") { Notes.pitchClass(it) },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text("Middle key of the piano: ${Notes.name(60)}    Chord: ${Notes.chordName("Am")}    Sharp: ${Notes.name(66)}", style = MaterialTheme.typography.bodyLarge)
                    }
                }

                SectionLabel("What you see during a lesson")
                SwitchRow("Piano roll (falling notes)", prefs.showPianoRoll) { v -> change { it.copy(showPianoRoll = v) } }
                SwitchRow("Hand placement (colours and finger numbers)", prefs.showHands) { v -> change { it.copy(showHands = v) } }
                SwitchRow("Score (staff)", prefs.showScore) { v -> change { it.copy(showScore = v) } }
                SwitchRow("Status information", prefs.showStatus) { v -> change { it.copy(showStatus = v) } }
                SwitchRow("Note names on the keys", prefs.showNoteNames) { v -> change { it.copy(showNoteNames = v) } }
            }

            // Right column: sound, timing, MIDI, data.
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionLabel("Sound and timing")
                SwitchRow("Metronome and count-in", prefs.metronome) { v -> change { it.copy(metronome = v) } }
                SwitchRow("Mute all app sound (hear only your own keyboard)", prefs.muted) { v -> change { it.copy(muted = v) } }
                SwitchRow("Play a sound for the keys I press", prefs.echoPlayedNotes) { v -> change { it.copy(echoPlayedNotes = v) } }
                Text("Turn the sound off if you play a real piano or keyboard with its own speakers.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Timing strictness", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Easy", "Normal", "Strict").forEachIndexed { i, label ->
                        PillToggle(label, prefs.strictness == i, { change { it.copy(strictness = i) } }, Modifier.weight(1f))
                    }
                }

                SectionLabel("MIDI keyboard")
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val status = when {
                            !midi.supported -> "MIDI is not supported on this tablet. Use the on-screen keyboard."
                            midi.connected -> "Connected: " + midi.deviceNames.joinToString(", ")
                            else -> "No MIDI keyboard detected."
                        }
                        Text(status, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Connect a class-compliant USB MIDI keyboard to the USB-C port with an OTG cable. " +
                                "It is detected automatically; you can plug and unplug it at any time.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                SectionLabel("Progress")
                OutlinedButton(
                    onClick = { confirmReset = true },
                    modifier = Modifier.heightIn(min = 56.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Reset all progress") }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all progress?") },
            text = { Text("Stars, unlocked lessons, streak and practice time will be erased. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        services.progress.resetAll()
                        confirmReset = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Selectable card showing how the first notes look in a naming system (always rendered in that system). */
@Composable
private fun NamingOption(naming: NoteNaming, title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 72.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        border = if (selected) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                listOf(60, 62, 64).joinToString(" ") { Notes.pitchClass(it, naming) },
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}
