package com.pianotutor.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.pianotutor.data.ImportedSongStore
import com.pianotutor.data.ProgressStore
import com.pianotutor.data.SettingsStore
import com.pianotutor.engine.AudioEngine
import com.pianotutor.engine.InputHub
import com.pianotutor.ui.AppServices
import com.pianotutor.ui.PianoTutorApp
import java.awt.Dimension
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File

/** User data lives in %APPDATA%\PianoTutor (the home directory is the fallback). */
private fun dataDir(): File {
    val base = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: System.getProperty("user.home")
    return File(base, "PianoTutor").apply { mkdirs() }
}

fun main() {
    val dir = dataDir()
    val services = AppServices(
        synth = AudioEngine(DesktopAudioOutput),
        midi = DesktopMidiInput(),
        progress = ProgressStore(FileKeyValueStore(File(dir, "${ProgressStore.FILE}.properties"))),
        // The settings store sets Notes.naming as soon as it is created.
        settings = SettingsStore(FileKeyValueStore(File(dir, "${SettingsStore.FILE}.properties"))),
        imported = ImportedSongStore(File(dir, "imported_songs.txt")),
    )
    services.midi.start()
    val keys = ComputerKeyboard()

    fun silence() {
        services.synth.allNotesOff()
        InputHub.clearHeld()
        keys.reset()
    }

    application {
        val state = rememberWindowState(size = DpSize(1280.dp, 800.dp), position = WindowPosition(Alignment.Center))
        Window(
            onCloseRequest = {
                services.midi.stop()
                services.synth.release()
                exitApplication()
            },
            state = state,
            title = "Piano Tutor",
            onKeyEvent = { e ->
                if (e.key == Key.F11) {
                    if (e.type == KeyEventType.KeyDown) {
                        state.placement =
                            if (state.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen
                    }
                    true
                } else keys.onKeyEvent(e)
            },
        ) {
            // The layouts are made for landscape tablets; keep the window from getting smaller than they can handle.
            remember(window) { window.minimumSize = Dimension(960, 600) }
            // Like onPause on Android: nothing keeps sounding or stays "held" once the window is left.
            DisposableEffect(window) {
                val listener = object : WindowAdapter() {
                    override fun windowDeactivated(e: WindowEvent) = silence()
                    override fun windowIconified(e: WindowEvent) = silence()
                }
                window.addWindowListener(listener)
                onDispose { window.removeWindowListener(listener) }
            }
            PianoTutorApp(services)
        }
    }
}
