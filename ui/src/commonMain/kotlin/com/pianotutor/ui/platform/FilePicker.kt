package com.pianotutor.ui.platform

import androidx.compose.runtime.Composable

/** Result of letting the user choose a file. Cancelling produces no result at all. */
sealed interface PickedFile {
    class Ok(val displayName: String?, val bytes: ByteArray) : PickedFile
    class Failed(val message: String) : PickedFile
}

const val FILE_TOO_LARGE_MESSAGE = "This file is larger than 2 MB, which is too big for a MIDI song."
const val FILE_UNREADABLE_MESSAGE = "Could not read that file."

/**
 * Returns a function that opens the platform's file chooser for a MIDI file and reports the content to [onPicked]
 * (on the main thread). Files above [maxBytes] are reported as [PickedFile.Failed].
 */
@Composable
expect fun rememberMidiFilePicker(maxBytes: Int, onPicked: (PickedFile) -> Unit): () -> Unit

/** Reads at most [maxBytes] from [input]; shared by the platform pickers. */
internal fun readLimited(input: java.io.InputStream, displayName: String?, maxBytes: Int): PickedFile {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(16 * 1024)
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        out.write(buf, 0, n)
        if (out.size() > maxBytes) return PickedFile.Failed(FILE_TOO_LARGE_MESSAGE)
    }
    return PickedFile.Ok(displayName, out.toByteArray())
}
