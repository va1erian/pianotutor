package com.pianotutor.ui.platform

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberMidiFilePicker(maxBytes: Int, onPicked: (PickedFile) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch { callback(withContext(Dispatchers.IO) { read(resolver, uri, maxBytes) }) }
    }
    return { launcher.launch(arrayOf("audio/midi", "audio/mid", "application/octet-stream", "*/*")) }
}

private fun read(resolver: ContentResolver, uri: Uri, maxBytes: Int): PickedFile = try {
    val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
    resolver.openInputStream(uri)?.use { readLimited(it, displayName, maxBytes) } ?: PickedFile.Failed("Could not open that file.")
} catch (e: Exception) {
    PickedFile.Failed(FILE_UNREADABLE_MESSAGE)
}
