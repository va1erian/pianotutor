package com.pianotutor.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pianotutor.content.Curriculum
import com.pianotutor.content.LessonText
import com.pianotutor.data.LessonProgress
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.NoteNaming
import com.pianotutor.music.Stage
import com.pianotutor.ui.AppServices

private const val MODE_MELODY = 0
private const val MODE_CHORD = 1

@Composable
fun HomeScreen(
    services: AppServices,
    onOpenLesson: (String) -> Unit,
    onDrill: () -> Unit,
    onOrientation: () -> Unit,
    onSettings: () -> Unit,
    onMySongs: () -> Unit,
) {
    val progress by services.progress.lessons.collectAsStateWithLifecycle()
    val stats by services.progress.stats.collectAsStateWithLifecycle()
    val todayMinutes by services.progress.todayMinutes.collectAsStateWithLifecycle()
    val naming = services.settings.prefs.collectAsStateWithLifecycle().value.noteNaming
    var mode by rememberSaveable { mutableIntStateOf(MODE_MELODY) }

    val kind = if (mode == MODE_MELODY) LessonKind.MELODY else LessonKind.CHORD
    val stages = if (kind == LessonKind.MELODY) Curriculum.melodyStages else Curriculum.chordStages

    Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left rail: mode switcher.
        Card(Modifier.weight(0.2f).widthIn(min = 190.dp).fillMaxHeight()) {
            Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Piano Tutor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
                RailItem("Melodies", "Learn songs note by note", selected = mode == MODE_MELODY) { mode = MODE_MELODY }
                RailItem("Chords", "Play chords together", selected = mode == MODE_CHORD) { mode = MODE_CHORD }
                RailItem("My songs", "Import your own MIDI files", selected = false, onClick = onMySongs)
                RailItem("Note drill", "Read notes on the staff", selected = false, onClick = onDrill)
                RailItem("Keyboard tour", "Find your way around the keys", selected = false, onClick = onOrientation)
                RailItem("Settings", "Views, note names, MIDI", selected = false, onClick = onSettings)
            }
        }

        Column(Modifier.weight(0.8f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val streak = services.progress.displayStreak(stats)
            val allLessons = stages.flatMap { it.lessons }
            val starsEarned = allLessons.sumOf { progress[it.id]?.stars ?: 0 }
            val continueLesson = allLessons.firstOrNull { services.progress.isUnlocked(it.id, progress) && (progress[it.id]?.stars ?: 0) == 0 }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                StatCard("Daily streak", if (streak == 1) "1 day" else "$streak days", Modifier.weight(1f))
                StatCard("Practised today", "${todayMinutes} min", Modifier.weight(1f))
                StatCard("Total practice", "${stats.totalMinutes} min", Modifier.weight(1f))
                StatCard("Stars", "$starsEarned / ${allLessons.size * 3}", Modifier.weight(1f))
                val target = continueLesson ?: allLessons.lastOrNull()
                if (target != null) {
                    Button(
                        onClick = { onOpenLesson(target.id) },
                        modifier = Modifier.weight(1.2f).heightIn(min = 56.dp),
                    ) {
                        Text(
                            if (continueLesson != null) "Continue: ${LessonText.render(target.title, naming)}" else "Play again",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            StageMap(
                kind = kind,
                stages = stages,
                progress = progress,
                naming = naming,
                services = services,
                onOpenLesson = onOpenLesson,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun RailItem(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
    }
}

@Composable
private fun StageMap(
    kind: LessonKind,
    stages: List<Stage>,
    progress: Map<String, LessonProgress>,
    naming: NoteNaming,
    services: AppServices,
    onOpenLesson: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Scroll the map to the first stage that still has unfinished lessons (once per mode).
    LaunchedEffect(kind) {
        val first = stages.indexOfFirst { st -> st.lessons.any { (progress[it.id]?.stars ?: 0) == 0 } }
        listState.scrollToItem(maxOf(first, 0))
    }
    BoxWithConstraints(modifier) {
        // About two and a half stage cards are visible: scales with the tablet width.
        val cardWidth = (maxWidth / 2.6f).coerceAtLeast(260.dp)
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(stages, key = { _, s -> "${s.kind}-${s.number}" }) { _, stage ->
                StageCard(stage, progress, naming, services, onOpenLesson, Modifier.width(cardWidth).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun StageCard(
    stage: Stage,
    progress: Map<String, LessonProgress>,
    naming: NoteNaming,
    services: AppServices,
    onOpenLesson: (String) -> Unit,
    modifier: Modifier,
) {
    val earned = stage.lessons.sumOf { progress[it.id]?.stars ?: 0 }
    val total = stage.lessons.size * 3
    Card(modifier) {
        Column(Modifier.padding(16.dp).fillMaxSize()) {
            Text("Stage ${stage.number}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(LessonText.render(stage.title, naming), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(LessonText.render(stage.description, naming), style = MaterialTheme.typography.bodyMedium, minLines = 2, maxLines = 3, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(8.dp))
            LinearProgressIndicator(progress = { if (total == 0) 0f else earned / total.toFloat() }, modifier = Modifier.fillMaxWidth())
            Text("$earned / $total stars", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp, bottom = 8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stage.lessons.forEachIndexed { i, lesson ->
                    LessonNode(
                        index = i + 1,
                        lesson = lesson,
                        progress = progress[lesson.id] ?: LessonProgress(),
                        unlocked = services.progress.isUnlocked(lesson.id, progress),
                        naming = naming,
                        onClick = { onOpenLesson(lesson.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonNode(index: Int, lesson: Lesson, progress: LessonProgress, unlocked: Boolean, naming: NoteNaming, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val done = progress.stars >= 1
    Surface(
        onClick = onClick,
        enabled = unlocked,
        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).alpha(if (unlocked) 1f else 0.55f),
        shape = RoundedCornerShape(14.dp),
        color = if (done) colors.secondaryContainer else colors.surfaceVariant,
        border = if (unlocked && !done) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = CircleShape, color = if (unlocked) colors.primary else colors.outline, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    if (unlocked) Text("$index", color = colors.onPrimary, fontWeight = FontWeight.Bold)
                    else Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = colors.surface, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(LessonText.render(lesson.title, naming), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!unlocked) {
                    Text("Earn a star on the previous lesson", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else if (progress.attempts > 0) {
                    Text("Best ${progress.bestAccuracy}%", style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(if (lesson.kind == LessonKind.MELODY) "Melody" else "Chords", style = MaterialTheme.typography.bodySmall)
                }
            }
            StarsText(progress.stars, size = 22.sp)
        }
    }
}
