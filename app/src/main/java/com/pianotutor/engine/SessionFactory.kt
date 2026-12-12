package com.pianotutor.engine

import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind

object DefaultSessionFactory : SessionFactory {
    override fun create(lesson: Lesson, synth: NoteSynth, clicks: ClickPlayer): PracticeSession =
        when (lesson.kind) {
            LessonKind.MELODY -> MelodySession(lesson, synth, clicks)
            LessonKind.CHORD -> ChordSession(lesson, synth, clicks)
        }
}
