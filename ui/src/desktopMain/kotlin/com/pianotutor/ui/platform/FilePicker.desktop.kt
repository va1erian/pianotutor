package com.pianotutor.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
actual fun rememberMidiFilePicker(maxBytes: Int, onPicked: (PickedFile) -> Unit): () -> Unit {
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onPicked)
    return {
        // The native Windows dialog; modal, so it returns once the user chose or cancelled.
        val dialog = FileDialog(null as Frame?, "Choose a MIDI file", FileDialog.LOAD)
        dialog.file = "*.mid;*.midi"
        dialog.isVisible = true
        val dir = dialog.directory
        val name = dialog.file
        if (dir != null && name != null) {
            scope.launch { callback(withContext(Dispatchers.IO) { read(File(dir, name), maxBytes) }) }
        }
    }
}

private fun read(file: File, maxBytes: Int): PickedFile = try {
    if (file.length() > maxBytes) PickedFile.Failed(FILE_TOO_LARGE_MESSAGE)
    else file.inputStream().use { readLimited(it, file.name, maxBytes) }
} catch (e: Exception) {
    PickedFile.Failed(FILE_UNREADABLE_MESSAGE)
}
