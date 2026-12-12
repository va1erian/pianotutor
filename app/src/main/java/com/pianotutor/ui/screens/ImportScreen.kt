package com.pianotutor.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pianotutor.content.LessonText
import com.pianotutor.engine.midi.ImportMode
import com.pianotutor.engine.midi.ImportOptions
import com.pianotutor.engine.midi.ImportOutcome
import com.pianotutor.engine.midi.SmfFile
import com.pianotutor.engine.midi.SmfParser
import com.pianotutor.engine.midi.SmfResult
import com.pianotutor.engine.midi.SongImporter
import com.pianotutor.music.Lesson
import com.pianotutor.music.Notes
import com.pianotutor.ui.AppServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_FILE_BYTES = 2 * 1024 * 1024

private class LoadedFile(val name: String, val hash: String, val file: SmfFile)

@Composable
fun ImportScreen(services: AppServices, onBack: () -> Unit, onOpenLesson: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val naming = services.settings.prefs.collectAsStateWithLifecycle().value.noteNaming
    val songs by services.imported.lessons.collectAsStateWithLifecycle()

    var loaded by remember { mutableStateOf<LoadedFile?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var mode by remember { mutableStateOf(ImportMode.MELODY_ONLY) }
    var name by remember { mutableStateOf("") }
    var savedMessage by remember { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<Lesson?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            savedMessage = null
            val result = withContext(Dispatchers.IO) { readAndParse(context.contentResolver, uri) }
            when (result) {
                is Picked.Failed -> { error = result.message; loaded = null }
                is Picked.Ok -> {
                    error = null
                    loaded = result.file
                    val best = result.file.file.tracks.maxByOrNull { it.noteCount }
                    selected = setOfNotNull(best?.index)
                    name = result.file.name
                    mode = ImportMode.MELODY_ONLY
                }
            }
        }
    }

    val current = loaded
    val preview: ImportOutcome? = remember(current, selected, mode, name) {
        if (current == null) null
        else SongImporter.import(
            current.file, current.hash,
            ImportOptions(trackIndices = selected, mode = mode, name = name),
            fallbackName = current.name,
        )
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ScreenTopBar("My songs", onBack)
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Left: import and configure.
            Card(Modifier.weight(1.1f).fillMaxHeight()) {
                Column(
                    Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "Import MIDI files you have the right to use. Files stay on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = { picker.launch(arrayOf("audio/midi", "audio/mid", "application/octet-stream", "*/*")) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                    ) { Text("Import MIDI file", style = MaterialTheme.typography.titleMedium) }

                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                    savedMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }

                    if (current != null) {
                        Text("File: ${current.name}", style = MaterialTheme.typography.labelLarge, maxLines = 2)
                        current.file.warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }

                        SectionLabel("Tracks to use")
                        current.file.tracks.forEach { t ->
                            val checked = t.index in selected
                            val low = t.notes.minOf { it.midi }
                            val high = t.notes.maxOf { it.midi }
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = MinTarget).toggleable(
                                    value = checked, role = Role.Checkbox,
                                    onValueChange = { selected = if (checked) selected - t.index else selected + t.index },
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Checkbox(checked = checked, onCheckedChange = null)
                                Text(
                                    "${t.name}  -  ${t.noteCount} notes, ${Notes.name(low, true, naming)} to ${Notes.name(high, true, naming)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                )
                            }
                        }

                        SectionLabel("How to play it")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillToggle("Melody only (right hand)", mode == ImportMode.MELODY_ONLY, { mode = ImportMode.MELODY_ONLY }, Modifier.weight(1f))
                            PillToggle("Both hands", mode == ImportMode.BOTH_HANDS, { mode = ImportMode.BOTH_HANDS }, Modifier.weight(1f))
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(60) },
                            label = { Text("Song name") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        when (preview) {
                            is ImportOutcome.Failure -> Text(preview.message, color = MaterialTheme.colorScheme.error)
                            is ImportOutcome.Success -> {
                                val s = preview.song
                                Text(
                                    "${s.noteCount} notes  -  ${s.bars} bars  -  ${s.bpm} bpm",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                s.warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary) }
                                Button(
                                    onClick = {
                                        services.imported.add(s.lesson)
                                        savedMessage = "Saved \"${s.lesson.title}\" to My songs."
                                        loaded = null
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                ) { Text("Save song") }
                            }
                            null -> {}
                        }
                    }
                }
            }

            // Right: saved songs.
            Card(Modifier.weight(0.9f).fillMaxHeight()) {
                Column(Modifier.padding(16.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Saved songs")
                    if (songs.isEmpty()) {
                        Text("No songs yet. Import a MIDI file to get started.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(songs, key = { it.id }) { song ->
                            SongRow(song, naming, onOpen = { onOpenLesson(song.id) }, onDelete = { toDelete = song })
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { song ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete song?") },
            text = { Text("\"${song.title}\" will be removed from this device.") },
            confirmButton = { TextButton(onClick = { services.imported.remove(song.id); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SongRow(song: Lesson, naming: com.pianotutor.music.NoteNaming, onOpen: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val bars = ((song.totalBeats / song.beatsPerBar.coerceAtLeast(1)) + 0.999).toInt().coerceAtLeast(1)
    Surface(shape = RoundedCornerShape(14.dp), color = colors.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                onClick = onOpen,
                color = colors.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).heightIn(min = 64.dp),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
                    Text(LessonText.render(song.title, naming), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                    Text(
                        "${song.melody?.notes?.size ?: 0} notes  -  $bars bars  -  ${song.bpm} bpm",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = MinTarget)) { Text("Delete") }
        }
    }
}

private sealed interface Picked {
    class Ok(val file: LoadedFile) : Picked
    class Failed(val message: String) : Picked
}

private fun readAndParse(resolver: android.content.ContentResolver, uri: Uri): Picked {
    return try {
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > MAX_FILE_BYTES) return Picked.Failed("This file is larger than 2 MB, which is too big for a MIDI song.")
            }
            out.toByteArray()
        } ?: return Picked.Failed("Could not open that file.")
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        val base = (displayName ?: "Imported song").substringBeforeLast('.').ifBlank { "Imported song" }
        when (val r = SmfParser.parse(bytes)) {
            is SmfResult.Error -> Picked.Failed(r.message)
            is SmfResult.Success -> Picked.Ok(LoadedFile(base, SongImporter.hashBytes(bytes), r.file))
        }
    } catch (e: Exception) {
        Picked.Failed("Could not read that file.")
    }
}
