package com.pianotutor.data

import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Melody
import com.pianotutor.music.NoteEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ImportedSongSerializerTest {
    private fun lesson(id: String, title: String = "Tab\there\nand \\ slash") = Lesson(
        id = id, kind = LessonKind.MELODY, title = title, goal = "Learn it", tips = listOf("one", "two\twith tab"),
        handPositionHint = "Right hand near {C4}.",
        melody = Melody(
            id, title, 120, 3,
            listOf(NoteEvent(60, 0.0, 0.25, Hand.RIGHT), NoteEvent(48, 0.75, 1.5, Hand.LEFT), NoteEvent(72, 2.0, 0.333333, Hand.RIGHT)),
            keyName = "",
        ),
    )

    @Test fun roundTrip() {
        val input = listOf(lesson("imp-a"), lesson("imp-b", "Second"))
        val out = ImportedSongSerializer.deserialize(ImportedSongSerializer.serialize(input))
        assertEquals(input, out)
    }

    @Test fun garbageAndEmpty() {
        assertTrue(ImportedSongSerializer.deserialize("").isEmpty())
        assertTrue(ImportedSongSerializer.deserialize("hello\nworld").isEmpty())
        assertTrue(ImportedSongSerializer.deserialize("PTSONGS1\nL\tx\n").isEmpty())
    }

    @Test fun damagedSongIsSkippedOthersKept() {
        val good = ImportedSongSerializer.serialize(listOf(lesson("imp-a")))
        val bad = good.replace("N\t60\t0.0\t0.25\tR", "N\tabc\t0.0\t0.25\tR")
        val both = bad + good.removePrefix("PTSONGS1\n").replace("imp-a", "imp-b")
        assertEquals(listOf("imp-b"), ImportedSongSerializer.deserialize(both).map { it.id })
    }

    @Test fun storeAddReplaceRemoveAndPersist() {
        val f = File.createTempFile("songs", ".txt")
        f.delete()
        try {
            val s = ImportedSongStore(f)
            assertTrue(s.lessons.value.isEmpty())
            s.add(lesson("imp-a")); s.add(lesson("imp-b")); s.add(lesson("imp-a", "Renamed"))
            assertEquals(listOf("imp-b", "imp-a"), s.lessons.value.map { it.id })
            assertEquals("Renamed", s.lessonById("imp-a")?.title)
            val reloaded = ImportedSongStore(f)
            assertEquals(2, reloaded.lessons.value.size)
            reloaded.remove("imp-b")
            assertNull(reloaded.lessonById("imp-b"))
            assertEquals(1, ImportedSongStore(f).lessons.value.size)
        } finally {
            f.delete()
        }
    }
}
