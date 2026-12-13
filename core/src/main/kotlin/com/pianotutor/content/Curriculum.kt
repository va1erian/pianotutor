package com.pianotutor.content

import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Stage

/**
 * The whole course. Two independent tracks: [melodyStages] (mode 1) and [chordStages] (mode 2).
 * Texts contain LessonText tokens: run LessonText.render on Stage.title/description, Lesson.title/goal/tips/
 * handPositionHint and Melody.keyName before showing them.
 */
object Curriculum {
    val melodyStages: List<Stage> = MelodyStages.stages
    val chordStages: List<Stage> = ChordStages.stages
    val allLessons: List<Lesson> = (melodyStages + chordStages).flatMap { it.lessons }

    private val byId: Map<String, Lesson> = allLessons.associateBy { it.id }
    private val stageByLessonId: Map<String, Stage> =
        (melodyStages + chordStages).flatMap { st -> st.lessons.map { it.id to st } }.toMap()
    private val trackOf: Map<LessonKind, List<Lesson>> = mapOf(
        LessonKind.MELODY to melodyStages.flatMap { it.lessons },
        LessonKind.CHORD to chordStages.flatMap { it.lessons },
    )

    fun lessonById(id: String): Lesson? = byId[id]

    fun stageOf(lessonId: String): Stage? = stageByLessonId[lessonId]

    /** Next lesson in the same track (melody stays in melody, chords in chords); null after the last one. */
    fun nextLesson(id: String): Lesson? {
        val lesson = byId[id] ?: return null
        val track = trackOf.getValue(lesson.kind)
        return track.getOrNull(track.indexOfFirst { it.id == id } + 1)
    }

    fun stages(kind: LessonKind): List<Stage> = if (kind == LessonKind.MELODY) melodyStages else chordStages
}
