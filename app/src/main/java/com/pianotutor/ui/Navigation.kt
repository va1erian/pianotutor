package com.pianotutor.ui

import android.net.Uri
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
import com.pianotutor.content.Curriculum
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pianotutor.data.ImportedSongStore
import com.pianotutor.data.ProgressStore
import com.pianotutor.ui.screens.ImportScreen
import com.pianotutor.data.SettingsStore
import com.pianotutor.engine.AudioEngine
import com.pianotutor.engine.MidiInputManager
import com.pianotutor.ui.components.AppTheme
import com.pianotutor.ui.screens.DrillScreen
import com.pianotutor.ui.screens.HomeScreen
import com.pianotutor.ui.screens.LessonScreen
import com.pianotutor.ui.screens.OrientationScreen
import com.pianotutor.ui.screens.SettingsScreen

/** Everything the screens share; created once by MainActivity. */
class AppServices(
    val synth: AudioEngine,
    val midi: MidiInputManager,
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
    fun lesson(id: String) = "lesson/${Uri.encode(id)}"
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
                        val lesson = entry.arguments?.getString("id")?.let { Curriculum.lessonById(it) ?: services.imported.lessonById(it) }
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
