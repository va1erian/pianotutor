package com.pianotutor.data

import android.content.Context
import com.pianotutor.content.Curriculum
import com.pianotutor.music.LessonKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** Saves per-lesson progress, practice time and the daily streak in SharedPreferences. */
class ProgressStore(
    context: Context,
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
) {
    private val sp = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private val _lessons = MutableStateFlow(loadLessons())
    val lessons: StateFlow<Map<String, LessonProgress>> = _lessons.asStateFlow()

    private var totalSeconds = sp.getLong(K_TOTAL_SEC, 0L)
    private var todaySecondsRaw = sp.getLong(K_TODAY_SEC, 0L)
    private var todayDay = sp.getLong(K_TODAY_DAY, 0L)

    private val _stats = MutableStateFlow(
        PracticeStats(
            streakDays = sp.getInt(K_STREAK, 0),
            totalMinutes = (totalSeconds / 60).toInt(),
            lastPracticeDay = sp.getLong(K_LAST_DAY, 0L),
        )
    )
    val stats: StateFlow<PracticeStats> = _stats.asStateFlow()

    private val _todayMinutes = MutableStateFlow(currentTodayMinutes())
    /** Minutes practised today. */
    val todayMinutes: StateFlow<Int> = _todayMinutes.asStateFlow()

    /** Lesson ids of each track in play order. */
    private val tracks: Map<LessonKind, List<String>> by lazy {
        mapOf(
            LessonKind.MELODY to Curriculum.melodyStages.flatMap { s -> s.lessons.map { it.id } },
            LessonKind.CHORD to Curriculum.chordStages.flatMap { s -> s.lessons.map { it.id } },
        )
    }

    fun progressOf(lessonId: String): LessonProgress = _lessons.value[lessonId] ?: LessonProgress()

    /** True when the lesson can be played: first of its track, or previous lesson has at least one star. */
    fun isUnlocked(lessonId: String, progress: Map<String, LessonProgress> = _lessons.value): Boolean {
        val track = tracks.values.firstOrNull { lessonId in it } ?: return false
        return isUnlockedIn(track, lessonId, progress)
    }

    @Synchronized
    fun recordResult(lessonId: String, stars: Int, accuracyPercent: Int) {
        val old = progressOf(lessonId)
        update(
            lessonId,
            old.copy(
                stars = maxOf(old.stars, stars.coerceIn(0, 3)),
                bestAccuracy = maxOf(old.bestAccuracy, accuracyPercent.coerceIn(0, 100)),
                passedFreePlay = true, // a result is only reached after the free-play phase
                attempts = old.attempts + 1,
            )
        )
    }

    @Synchronized
    fun markFreePlayPassed(lessonId: String) {
        val old = progressOf(lessonId)
        if (!old.passedFreePlay) update(lessonId, old.copy(passedFreePlay = true))
    }

    /** Adds practice time (also counts the day for the streak, even for 0 seconds). */
    @Synchronized
    fun recordPractice(seconds: Long) {
        val day = today()
        val secs = seconds.coerceIn(0L, MAX_SESSION_SECONDS)
        if (todayDay != day) {
            todayDay = day
            todaySecondsRaw = 0L
        }
        todaySecondsRaw += secs
        totalSeconds += secs
        val advanced = registerPracticeDay(_stats.value, day)
        val stats = advanced.copy(totalMinutes = (totalSeconds / 60).toInt())
        sp.edit()
            .putLong(K_TOTAL_SEC, totalSeconds)
            .putLong(K_TODAY_SEC, todaySecondsRaw)
            .putLong(K_TODAY_DAY, todayDay)
            .putInt(K_STREAK, stats.streakDays)
            .putLong(K_LAST_DAY, stats.lastPracticeDay)
            .apply()
        _stats.value = stats
        _todayMinutes.value = currentTodayMinutes()
    }

    /** Streak to display: a streak that was not continued yesterday or today shows as 0. */
    fun displayStreak(stats: PracticeStats = _stats.value): Int = effectiveStreak(stats, today())

    @Synchronized
    fun resetAll() {
        sp.edit().clear().apply()
        totalSeconds = 0L
        todaySecondsRaw = 0L
        todayDay = 0L
        _lessons.value = emptyMap()
        _stats.value = PracticeStats()
        _todayMinutes.value = 0
    }

    private fun currentTodayMinutes(): Int = if (todayDay == today()) (todaySecondsRaw / 60).toInt() else 0

    private fun update(lessonId: String, p: LessonProgress) {
        sp.edit().putString(LESSON_PREFIX + lessonId, "${p.stars},${p.bestAccuracy},${if (p.passedFreePlay) 1 else 0},${p.attempts}").apply()
        _lessons.value = _lessons.value + (lessonId to p)
    }

    private fun loadLessons(): Map<String, LessonProgress> {
        val out = HashMap<String, LessonProgress>()
        for ((key, value) in sp.all) {
            if (!key.startsWith(LESSON_PREFIX) || value !is String) continue
            val parts = value.split(",")
            if (parts.size < 4) continue
            val stars = parts[0].toIntOrNull() ?: continue
            val acc = parts[1].toIntOrNull() ?: continue
            val free = parts[2] == "1"
            val attempts = parts[3].toIntOrNull() ?: continue
            out[key.removePrefix(LESSON_PREFIX)] = LessonProgress(stars, acc, free, attempts)
        }
        return out
    }

    companion object {
        private const val FILE = "piano_tutor_progress"
        private const val LESSON_PREFIX = "lesson."
        private const val K_TOTAL_SEC = "total_seconds"
        private const val K_TODAY_SEC = "today_seconds"
        private const val K_TODAY_DAY = "today_day"
        private const val K_STREAK = "streak_days"
        private const val K_LAST_DAY = "last_practice_day"
        private const val MAX_SESSION_SECONDS = 4L * 3600L

        /** Unlock rule: first lesson of a track, or the previous lesson of the track has stars >= 1. */
        fun isUnlockedIn(track: List<String>, lessonId: String, progress: Map<String, LessonProgress>): Boolean {
            val i = track.indexOf(lessonId)
            if (i < 0) return false
            if (i == 0) return true
            return (progress[track[i - 1]]?.stars ?: 0) >= 1
        }

        /** Counts [day] (epoch day) as a practice day: consecutive days extend the streak. */
        fun registerPracticeDay(stats: PracticeStats, day: Long): PracticeStats = when {
            stats.lastPracticeDay == day -> if (stats.streakDays == 0) stats.copy(streakDays = 1) else stats
            stats.lastPracticeDay == day - 1 && stats.streakDays > 0 ->
                stats.copy(streakDays = stats.streakDays + 1, lastPracticeDay = day)
            else -> stats.copy(streakDays = 1, lastPracticeDay = day)
        }

        /** Streak that is still alive on [day]. */
        fun effectiveStreak(stats: PracticeStats, day: Long): Int =
            if (stats.lastPracticeDay == day || stats.lastPracticeDay == day - 1) stats.streakDays else 0
    }
}
