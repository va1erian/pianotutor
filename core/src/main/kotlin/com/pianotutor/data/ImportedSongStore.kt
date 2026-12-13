package com.pianotutor.data

import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Melody
import com.pianotutor.music.NoteEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Pure text format for imported melody lessons (no org.json, so it runs in JVM unit tests).
 * Line based, tab separated, with \\, \t and \n escaped inside fields:
 *   PTSONGS1
 *   L <id> <title> <goal> <handHint> <bpm> <beatsPerBar> <keyName>
 *   T <tip>            (0..n)
 *   N <midi> <start> <duration> <L|R>   (0..n)
 *   E
 */
object ImportedSongSerializer {
    private const val HEADER = "PTSONGS1"

    fun serialize(lessons: List<Lesson>): String = buildString {
        append(HEADER).append('\n')
        for (l in lessons) {
            val m = l.melody ?: continue
            append("L\t").append(esc(l.id)).append('\t').append(esc(l.title)).append('\t').append(esc(l.goal)).append('\t')
                .append(esc(l.handPositionHint)).append('\t').append(m.bpm).append('\t').append(m.beatsPerBar).append('\t')
                .append(esc(m.keyName)).append('\n')
            l.tips.forEach { append("T\t").append(esc(it)).append('\n') }
            for (n in m.notes) {
                append("N\t").append(n.midi).append('\t').append(n.startBeat).append('\t').append(n.durationBeats).append('\t')
                    .append(if (n.hand == Hand.LEFT) 'L' else 'R').append('\n')
            }
            append("E\n")
        }
    }

    /** Parses what [serialize] wrote. Damaged songs are skipped; garbage gives an empty list. */
    fun deserialize(text: String): List<Lesson> {
        val lines = text.split('\n')
        if (lines.firstOrNull()?.trim() != HEADER) return emptyList()
        val out = mutableListOf<Lesson>()
        var head: List<String>? = null
        var tips = mutableListOf<String>()
        var notes = mutableListOf<NoteEvent>()
        var bad = false
        for (line in lines.drop(1)) {
            if (line.isEmpty()) continue
            val f = line.split('\t')
            try {
                when (f[0]) {
                    "L" -> { head = f; tips = mutableListOf(); notes = mutableListOf(); bad = false }
                    "T" -> tips += unesc(f[1])
                    "N" -> notes += NoteEvent(f[1].toInt(), f[2].toDouble(), f[3].toDouble(), if (f[4] == "L") Hand.LEFT else Hand.RIGHT, null)
                    "E" -> {
                        val h = head
                        if (h != null && !bad && notes.isNotEmpty()) {
                            val id = unesc(h[1]); val title = unesc(h[2])
                            out += Lesson(
                                id = id, kind = LessonKind.MELODY, title = title, goal = unesc(h[3]), tips = tips.toList(),
                                handPositionHint = unesc(h[4]),
                                melody = Melody(id, title, h[5].toInt(), h[6].toInt(), notes.sortedBy { it.startBeat }, unesc(h[7])),
                            )
                        }
                        head = null
                    }
                }
            } catch (e: Exception) {
                bad = true
            }
        }
        return out
    }

    private fun esc(s: String): String = buildString {
        for (c in s) when (c) {
            '\\' -> append("\\\\")
            '\t' -> append("\\t")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(c)
        }
    }

    private fun unesc(s: String): String {
        if ('\\' !in s) return s
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                i++
                when (s[i]) { 't' -> sb.append('\t'); 'n' -> sb.append('\n'); 'r' -> sb.append('\r'); else -> sb.append(s[i]) }
            } else sb.append(c)
            i++
        }
        return sb.toString()
    }
}

/** Keeps the learner's imported songs in one file in the app's private storage. Nothing leaves the device. */
class ImportedSongStore(private val file: File) {
    private val _lessons = MutableStateFlow(load())
    val lessons: StateFlow<List<Lesson>> = _lessons.asStateFlow()

    fun lessonById(id: String): Lesson? = _lessons.value.firstOrNull { it.id == id }

    /** Adds the song, replacing one with the same id. */
    @Synchronized
    fun add(lesson: Lesson) {
        _lessons.value = _lessons.value.filter { it.id != lesson.id } + lesson
        save()
    }

    @Synchronized
    fun remove(id: String) {
        _lessons.value = _lessons.value.filter { it.id != id }
        save()
    }

    private fun load(): List<Lesson> = try {
        if (file.exists()) ImportedSongSerializer.deserialize(file.readText(Charsets.UTF_8)) else emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    private fun save() {
        try {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(ImportedSongSerializer.serialize(_lessons.value), Charsets.UTF_8)
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        } catch (e: Exception) {
            // Keep the in-memory list; the next change retries.
        }
    }
}
