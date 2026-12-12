package com.pianotutor.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.pianotutor.content.Curriculum
import com.pianotutor.content.LessonText
import com.pianotutor.data.ProgressStore
import com.pianotutor.data.ViewPrefs
import com.pianotutor.engine.BasePracticeSession
import com.pianotutor.engine.DefaultSessionFactory
import com.pianotutor.engine.Scoring
import com.pianotutor.engine.InputHub
import com.pianotutor.engine.KeyEvent
import com.pianotutor.engine.MidiStatus
import com.pianotutor.engine.Phase
import com.pianotutor.engine.SessionState
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.NoteNaming
import com.pianotutor.ui.AppServices
import com.pianotutor.ui.components.PianoKeyboard
import com.pianotutor.ui.components.PianoRollView
import com.pianotutor.ui.components.ScoreView
import com.pianotutor.ui.components.StatusPanel
import com.pianotutor.ui.components.fingerHintsFor
import com.pianotutor.ui.components.keyboardRangeFor
import kotlinx.coroutines.isActive

/** Tracks practice time while a lesson is actually being played (not the intro or result screens). */
private class PracticeClock(private val store: ProgressStore) {
    private var mark = 0L
    fun begin() { if (mark == 0L) mark = System.nanoTime() }
    fun flush() {
        if (mark != 0L) {
            store.recordPractice((System.nanoTime() - mark) / 1_000_000_000L)
            mark = 0L
        }
    }
}

@Composable
fun LessonScreen(
    lesson: Lesson,
    services: AppServices,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
) {
    val synth = services.synth
    val session = remember(lesson.id) { DefaultSessionFactory.create(lesson, synth, synth) }
    val clock = remember(lesson.id) { PracticeClock(services.progress) }
    val state by session.state.collectAsStateWithLifecycle()
    val prefs by services.settings.prefs.collectAsStateWithLifecycle()
    val midi by services.midi.status.collectAsStateWithLifecycle()
    val held by InputHub.held.collectAsStateWithLifecycle()
    val naming = prefs.noteNaming

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    var interrupted by remember(lesson.id) { mutableStateOf(false) }

    // Frame loop: drives playhead, auto demo, metronome and misses of the session.
    LaunchedEffect(session, resumed) {
        if (resumed) {
            while (isActive) withFrameNanos { session.tick(System.nanoTime()) }
        }
    }

    // Keyboard input from MIDI and touch goes to the session, which also sounds the keys when echo is on.
    LaunchedEffect(session, prefs.strictness) {
        (session as? BasePracticeSession)?.timingWindowBeats = Scoring.windowForStrictness(prefs.strictness)
    }
    LaunchedEffect(session, prefs.echoPlayedNotes) {
        (session as? BasePracticeSession)?.echoPlayerNotes = prefs.echoPlayedNotes
    }
    LaunchedEffect(session) {
        InputHub.events.collect { e -> session.onKey(e) }
    }

    LaunchedEffect(session, prefs.metronome, state.phase) { session.setMetronome(prefs.metronome) }

    // Persist progress and practice time.
    LaunchedEffect(state.phase, state.attempt) {
        when (state.phase) {
            Phase.INTRO -> Unit
            Phase.LISTEN, Phase.FREE_PLAY -> clock.begin()
            Phase.TEMPO -> {
                services.progress.markFreePlayPassed(lesson.id)
                clock.begin()
            }
            Phase.RESULT -> {
                services.progress.recordResult(lesson.id, state.stars, state.accuracyPercent)
                clock.flush()
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        val phase = session.state.value.phase
        interrupted = phase == Phase.LISTEN || phase == Phase.FREE_PLAY || phase == Phase.TEMPO
        session.stop()
        synth.allNotesOff()
        InputHub.clearHeld()
        clock.flush()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val phase = session.state.value.phase
        if (phase != Phase.INTRO && phase != Phase.RESULT) clock.begin()
    }
    DisposableEffect(session) {
        onDispose {
            session.stop()
            synth.allNotesOff()
            InputHub.clearHeld()
            clock.flush()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sidePadding = 12.dp
        val keyboardHeight = (maxHeight * 0.30f).coerceAtMost(260.dp)
        val (low, high) = remember(lesson.id, maxWidth.value.toInt()) {
            keyboardRangeFor(lesson, (maxWidth - sidePadding * 2).value)
        }
        val fingerHints = remember(state.expectedNow, state.phase, prefs.showHands) {
            if (prefs.showHands) fingerHintsFor(state) else emptyMap()
        }

        Column(
            Modifier.fillMaxSize().padding(horizontal = sidePadding, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LessonHeader(
                lesson = lesson,
                naming = naming,
                prefs = prefs,
                onBack = onBack,
                onPrefs = { services.settings.update(it) },
            )
            ControlRow(
                phase = state.phase,
                tempoPercent = state.tempoPercent,
                ladder = state.tempoLadder,
                passed = state.passedPhase,
                onSkipListen = session::next,
                onListenAgain = session::listenAgain,
                onRetry = session::retry,
                onNext = session::next,
            )
            Text(
                coachMessage(state),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            ViewsArea(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = state,
                prefs = prefs,
                midi = midi,
                low = low,
                high = high,
            )
            PianoKeyboard(
                modifier = Modifier.fillMaxWidth().height(keyboardHeight),
                lowMidi = low,
                highMidi = high,
                pressed = held,
                expected = state.expectedNow,
                wrong = state.wrongNotes,
                fingerHints = fingerHints,
                showNoteNames = prefs.showNoteNames,
                showHands = prefs.showHands,
                onKeyDown = { InputHub.emit(KeyEvent(it, 90, true, System.nanoTime())) },
                onKeyUp = { InputHub.emit(KeyEvent(it, 0, false, System.nanoTime())) },
            )
        }

        when {
            state.phase == Phase.INTRO -> Scrim {
                IntroCard(lesson, naming, onStart = session::start, onBack = onBack)
            }
            state.phase == Phase.RESULT -> Scrim {
                ResultCard(
                    state = state,
                    nextLesson = Curriculum.nextLesson(lesson.id),
                    naming = naming,
                    onRetry = session::retry,
                    onNext = onOpenLesson,
                    onBack = onBack,
                )
            }
            interrupted -> Scrim {
                Card(Modifier.fillMaxWidth(0.4f)) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Paused", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("The lesson stopped while the app was in the background.", textAlign = TextAlign.Center)
                        Button(
                            onClick = {
                                interrupted = false
                                if (state.phase == Phase.LISTEN) session.listenAgain() else session.retry()
                            },
                            modifier = Modifier.heightIn(min = 56.dp),
                        ) { Text(if (state.phase == Phase.LISTEN) "Listen again" else "Resume") }
                        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back to the map") }
                    }
                }
            }
        }
    }
}

private fun coachMessage(state: SessionState): String = when {
    state.countInBeats > 0 -> "Get ready... ${state.countInBeats}"
    state.message.isNotBlank() -> state.message
    state.phase == Phase.INTRO -> "Read the goal, then press Start."
    state.phase == Phase.LISTEN -> "Listen and watch the keys light up."
    state.phase == Phase.FREE_PLAY -> "Play the highlighted keys. No rush, the lesson waits for you."
    state.phase == Phase.TEMPO -> "Follow the beat."
    else -> ""
}

@Composable
private fun LessonHeader(
    lesson: Lesson,
    naming: NoteNaming,
    prefs: ViewPrefs,
    onBack: () -> Unit,
    onPrefs: ((ViewPrefs) -> ViewPrefs) -> Unit,
) {
    val stage = Curriculum.stageOf(lesson.id)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ScreenTopBar(
            title = LessonText.render(lesson.title, naming),
            onBack = onBack,
            modifier = Modifier.weight(1f),
        ) {
            if (stage != null) {
                Text(
                    "Stage ${stage.number}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        PillToggle("Roll", prefs.showPianoRoll, { onPrefs { it.copy(showPianoRoll = !it.showPianoRoll) } })
        PillToggle("Hands", prefs.showHands, { onPrefs { it.copy(showHands = !it.showHands) } })
        PillToggle("Score", prefs.showScore, { onPrefs { it.copy(showScore = !it.showScore) } })
        PillToggle("Info", prefs.showStatus, { onPrefs { it.copy(showStatus = !it.showStatus) } })
        PillToggle("Metronome", prefs.metronome, { onPrefs { it.copy(metronome = !it.metronome) } })
        MuteToggle(prefs.muted, { onPrefs { it.copy(muted = !it.muted) } })
    }
}

@Composable
private fun ControlRow(
    phase: Phase,
    tempoPercent: Int,
    ladder: List<Int>,
    passed: Boolean,
    onSkipListen: () -> Unit,
    onListenAgain: () -> Unit,
    onRetry: () -> Unit,
    onNext: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhaseStepper(phase, tempoPercent, ladder, Modifier.weight(1f))
        val buttonModifier = Modifier.heightIn(min = 48.dp)
        when (phase) {
            Phase.LISTEN -> {
                OutlinedButton(onClick = onSkipListen, modifier = buttonModifier) { Text("Skip listen") }
            }
            Phase.FREE_PLAY, Phase.TEMPO -> {
                OutlinedButton(onClick = onListenAgain, modifier = buttonModifier) { Text("Listen again") }
                OutlinedButton(onClick = onRetry, modifier = buttonModifier) { Text("Retry") }
                Button(onClick = onNext, enabled = passed, modifier = buttonModifier) {
                    Text(if (phase == Phase.TEMPO) "Faster" else "Next")
                }
            }
            Phase.INTRO, Phase.RESULT -> Unit
        }
    }
}

/** LISTEN > FREE PLAY > TEMPO with the speed ladder rungs. */
@Composable
private fun PhaseStepper(phase: Phase, tempoPercent: Int, ladder: List<Int>, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StepChip("Listen", active = phase == Phase.LISTEN, done = phase.ordinal > Phase.LISTEN.ordinal)
        Text(">", color = MaterialTheme.colorScheme.outline)
        StepChip("Free play", active = phase == Phase.FREE_PLAY, done = phase.ordinal > Phase.FREE_PLAY.ordinal)
        Text(">", color = MaterialTheme.colorScheme.outline)
        val inTempo = phase == Phase.TEMPO
        val rungIndex = ladder.indexOf(tempoPercent)
        StepChip("Tempo", active = inTempo, done = phase == Phase.RESULT)
        ladder.forEachIndexed { i, rung ->
            StepChip(
                "$rung%",
                active = inTempo && rung == tempoPercent,
                done = phase == Phase.RESULT || (inTempo && rungIndex > i),
                small = true,
            )
        }
    }
}

@Composable
private fun StepChip(label: String, active: Boolean, done: Boolean, small: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = when {
            active -> colors.primary
            done -> colors.secondaryContainer
            else -> colors.surfaceVariant
        },
        contentColor = when {
            active -> colors.onPrimary
            done -> colors.onSecondaryContainer
            else -> colors.onSurfaceVariant
        },
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = if (small) 10.dp else 14.dp, vertical = 6.dp),
            style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

@Composable
private fun ViewsArea(
    modifier: Modifier,
    state: SessionState,
    prefs: ViewPrefs,
    midi: MidiStatus,
    low: Int,
    high: Int,
) {
    val showRoll = prefs.showPianoRoll
    val showScore = prefs.showScore
    val showStatus = prefs.showStatus
    if (!showRoll && !showScore && !showStatus) {
        // Nothing optional is visible: use the room for big coaching feedback.
        Box(modifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    coachMessage(state),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                if (state.phase == Phase.FREE_PLAY || state.phase == Phase.TEMPO) {
                    Text("${state.accuracyPercent}%  -  streak ${state.streak}", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        return
    }
    // The roll goes last so its notes fall directly onto the keyboard below, with matching key lanes.
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showScore || showStatus) {
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showScore) {
                    ScoreView(
                        modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)),
                        state = state,
                        showNoteNames = prefs.showNoteNames,
                    )
                }
                if (showStatus) {
                    StatusPanel(
                        modifier = Modifier.weight(if (showScore) 0.45f else 1f).fillMaxHeight(),
                        state = state,
                        midi = midi,
                    )
                }
            }
        }
        if (showRoll) {
            PianoRollView(
                modifier = Modifier.fillMaxWidth().weight(1.4f).clip(RoundedCornerShape(12.dp)),
                state = state,
                lowMidi = low,
                highMidi = high,
                showHands = prefs.showHands,
            )
        }
    }
}

/** Dimmed overlay that blocks input to the lesson underneath. */
@Composable
private fun Scrim(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun IntroCard(lesson: Lesson, naming: NoteNaming, onStart: () -> Unit, onBack: () -> Unit) {
    Card(Modifier.fillMaxWidth(0.6f).fillMaxHeight(0.9f)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (lesson.kind == LessonKind.MELODY) {
                        "Melody lesson" + (lesson.melody?.keyName?.takeIf { it.isNotBlank() }?.let { " - " + LessonText.render(it, naming) } ?: "")
                    } else "Chord lesson",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(LessonText.render(lesson.title, naming), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(LessonText.render(lesson.goal, naming), style = MaterialTheme.typography.titleMedium)
                if (lesson.handPositionHint.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("Hand position", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(LessonText.render(lesson.handPositionHint, naming), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                if (lesson.tips.isNotEmpty()) {
                    Text("Tips", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    lesson.tips.forEach { tip ->
                        Text("• " + LessonText.render(tip, naming), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text("Start", style = MaterialTheme.typography.titleMedium)
            }
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Back to the map") }
        }
    }
}

@Composable
private fun ResultCard(
    state: SessionState,
    nextLesson: Lesson?,
    naming: NoteNaming,
    onRetry: () -> Unit,
    onNext: (String) -> Unit,
    onBack: () -> Unit,
) {
    var revealed by remember(state.attempt) { mutableStateOf(false) }
    LaunchedEffect(state.attempt) { revealed = true }
    Card(Modifier.fillMaxWidth(0.5f)) {
        Column(
            Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                if (state.stars > 0) "Well done!" else "Keep practising",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 1..3) {
                    val earned = i <= state.stars
                    val scale by animateFloatAsState(
                        targetValue = if (revealed) 1f else 0f,
                        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
                        label = "star$i",
                    )
                    // Earned stars pop in one after the other (staggered through the delayed reveal).
                    val delayedReveal by animateFloatAsState(
                        targetValue = if (revealed && earned) 1f else 0f,
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 300, delayMillis = i * 350),
                        label = "starPop$i",
                    )
                    Text(
                        if (earned) "★" else "☆",
                        fontSize = 72.sp,
                        color = if (earned) StarGold else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.graphicsLayer {
                            val s = if (earned) delayedReveal * scale else scale
                            scaleX = s
                            scaleY = s
                        },
                    )
                }
            }
            Text("Accuracy ${state.accuracyPercent}%", style = MaterialTheme.typography.titleLarge)
            if (state.message.isNotBlank()) {
                Text(LessonText.render(state.message, naming), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRetry, modifier = Modifier.heightIn(min = 56.dp)) { Text("Try again") }
                if (nextLesson != null && state.stars >= 1) {
                    Button(onClick = { onNext(nextLesson.id) }, modifier = Modifier.heightIn(min = 56.dp)) { Text("Next lesson") }
                }
            }
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text("Back to the map") }
        }
    }
}
