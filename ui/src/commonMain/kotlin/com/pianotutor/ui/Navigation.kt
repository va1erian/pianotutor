package com.pianotutor.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.pianotutor.content.Curriculum
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pianotutor.data.ImportedSongStore
import com.pianotutor.data.ProgressStore
import com.pianotutor.ui.screens.ImportScreen
import com.pianotutor.data.SettingsStore
import com.pianotutor.engine.AudioEngine
import com.pianotutor.engine.MidiInput
import com.pianotutor.ui.components.AppTheme
import com.pianotutor.ui.screens.DrillScreen
import com.pianotutor.ui.screens.HomeScreen
import com.pianotutor.ui.screens.LessonScreen
import com.pianotutor.ui.screens.OrientationScreen
import com.pianotutor.ui.screens.SettingsScreen

/** Everything the screens share; created once by the platform entry point (MainActivity, desktop main). */
class AppServices(
    val synth: AudioEngine,
    val midi: MidiInput,
    val progress: ProgressStore,
    val settings: SettingsStore,
    val imported: ImportedSongStore,
)

object Routes {
    const val HOME = "home"
    const val DRILL = "drill"
    const val ORIENTATION = "orientation"
    const val SETTINGS = "settings"
    const val MY_SONGS = "mysongs"
    const val LESSON_PATTERN = "lesson/{id}"
    fun lesson(id: String) = "lesson/${encodePathSegment(id)}"

    /** Percent-encodes everything except unreserved URL characters (UTF-8), so any lesson id is one path segment. */
    private fun encodePathSegment(s: String): String = buildString {
        for (b in s.encodeToByteArray()) {
            val c = (b.toInt() and 0xFF).toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c in "-_.~") append(c)
            else append('%').append((b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
        }
    }
}

@Composable
fun PianoTutorApp(services: AppServices) {
    val appPrefs by services.settings.prefs.collectAsStateWithLifecycle()
    LaunchedEffect(appPrefs.muted) { services.synth.muted = appPrefs.muted }
    AppTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                val nav = rememberNavController()
                NavHost(navController = nav, startDestination = Routes.HOME) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            services = services,
                            onOpenLesson = { nav.safeNavigate(Routes.lesson(it)) },
                            onDrill = { nav.safeNavigate(Routes.DRILL) },
                            onOrientation = { nav.safeNavigate(Routes.ORIENTATION) },
                            onSettings = { nav.safeNavigate(Routes.SETTINGS) },
                            onMySongs = { nav.safeNavigate(Routes.MY_SONGS) },
                        )
                    }
                    composable(
                        Routes.LESSON_PATTERN,
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) { entry ->
                        val lesson = entry.arguments?.read { getStringOrNull("id") }?.let { Curriculum.lessonById(it) ?: services.imported.lessonById(it) }
                        if (lesson == null) {
                            LaunchedEffect(Unit) { nav.popBackStack() }
                        } else {
                            LessonScreen(
                                lesson = lesson,
                                services = services,
                                onBack = { nav.safePop() },
                                onOpenLesson = { next -> nav.openLessonReplacing(next) },
                            )
                        }
                    }
                    composable(Routes.DRILL) { DrillScreen(services, onBack = { nav.safePop() }) }
                    composable(Routes.ORIENTATION) { OrientationScreen(services, onBack = { nav.safePop() }) }
                    composable(Routes.MY_SONGS) {
                        ImportScreen(services, onBack = { nav.safePop() }, onOpenLesson = { nav.safeNavigate(Routes.lesson(it)) })
                    }
                    composable(Routes.SETTINGS) { SettingsScreen(services, onBack = { nav.safePop() }) }
                }
            }
        }
    }
}

/** Opens another lesson in place of the current one, so Back returns to the map. */
private fun NavHostController.openLessonReplacing(id: String) {
    if (!isResumed()) return
    navigate(Routes.lesson(id)) {
        popUpTo(Routes.LESSON_PATTERN) { inclusive = true }
    }
}

/** True when the current destination is fully shown, i.e. not mid-transition after an earlier tap. */
private fun NavHostController.isResumed(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

private fun NavHostController.safePop() {
    if (isResumed() && previousBackStackEntry != null) popBackStack()
}

private fun NavHostController.safeNavigate(route: String) {
    if (isResumed()) navigate(route)
}
