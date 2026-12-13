package com.pianotutor

import android.app.Application
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.pianotutor.data.ImportedSongStore
import com.pianotutor.data.ProgressStore
import com.pianotutor.data.SettingsStore
import com.pianotutor.engine.AudioEngine
import com.pianotutor.engine.InputHub
import com.pianotutor.platform.AndroidAudioOutput
import com.pianotutor.platform.MidiInputManager
import com.pianotutor.platform.SharedPrefsStore
import com.pianotutor.ui.AppServices
import com.pianotutor.ui.PianoTutorApp

/** Owns the long-lived services so they survive Activity recreation. */
class ServicesHolder(app: Application) : AndroidViewModel(app) {
    val services: AppServices = AppServices(
        synth = AudioEngine(AndroidAudioOutput),
        midi = MidiInputManager(app),
        // The settings store sets Notes.naming as soon as it is created.
        progress = ProgressStore(SharedPrefsStore(app, ProgressStore.FILE)),
        settings = SettingsStore(SharedPrefsStore(app, SettingsStore.FILE)),
        imported = ImportedSongStore(java.io.File(app.filesDir, "imported_songs.txt")),
    )

    override fun onCleared() {
        services.midi.stop()
        services.synth.release()
    }
}

class MainActivity : ComponentActivity() {
    private val holder: ServicesHolder by viewModels()
    private val services: AppServices get() = holder.services

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        hideSystemBars()

        setContent { PianoTutorApp(services) }
    }

    override fun onStart() {
        super.onStart()
        services.midi.start()
    }

    override fun onPause() {
        services.synth.allNotesOff()
        InputHub.clearHeld()
        super.onPause()
    }

    override fun onStop() {
        services.midi.stop()
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
