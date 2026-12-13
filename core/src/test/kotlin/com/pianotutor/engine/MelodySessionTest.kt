package com.pianotutor.engine

import com.pianotutor.music.Hand
import com.pianotutor.music.NoteEvent
import com.pianotutor.music.NoteNaming
import com.pianotutor.music.Notes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MelodySessionTest {
    @After fun resetNaming() { Notes.naming = NoteNaming.LETTERS }

    private fun toFreePlay(h: Harness) {
        h.session.start()
        h.session.next() // skip listen
    }

    /** Plays the whole current tempo rung perfectly. */
    private fun playRung(h: Harness, notes: List<NoteEvent>) {
        for (n in notes) { h.runToBeat(n.startBeat); h.tap(n.midi) }
        h.advanceMs(4000)
    }

    @Test fun startsInIntroAndStartMovesToListen() {
        val h = harnessFor(melodyLesson(cde()))
        assertEquals(Phase.INTRO, h.st.phase)
        assertEquals(setOf(60), h.st.expectedNow)
        h.session.start()
        assertEquals(Phase.LISTEN, h.st.phase)
        assertTrue(h.st.running)
    }

    @Test fun listenPlaysNotesInOrderThenGoesToFreePlay() {
        val h = harnessFor(melodyLesson(cde()))
        h.session.start()
        h.advanceMs(100)
        assertTrue(h.synth.calls.contains("on:60"))
        assertFalse(h.synth.calls.contains("on:62"))
        assertEquals(TargetStatus.ACTIVE, h.st.targets[0])
        assertEquals(setOf(60), h.st.expectedNow)
        h.advanceMs(1500) // 3 beats = 1500 ms
        assertEquals(Phase.FREE_PLAY, h.st.phase)
        val order = h.synth.calls.filter { it.startsWith("on:") }
        assertEquals(listOf("on:60", "on:62", "on:64"), order)
        assertTrue(h.synth.calls.indexOf("off:60") < h.synth.calls.indexOf("on:62"))
        assertTrue(h.synth.calls.contains("all"))
        assertFalse(h.clicks.clicks.isEmpty())
        assertTrue(h.clicks.clicks.first()) // accent on beat 1
    }

    @Test fun metronomeCanBeDisabledDuringListen() {
        val h = harnessFor(melodyLesson(cde()))
        h.session.setMetronome(false)
        h.session.start()
        h.advanceMs(1600)
        assertTrue(h.clicks.clicks.isEmpty())
    }

    @Test fun nextSkipsListenAndSilencesDemo() {
        val h = harnessFor(melodyLesson(cde()))
        h.session.start()
        h.advanceMs(100)
        h.session.next()
        assertEquals(Phase.FREE_PLAY, h.st.phase)
        assertEquals("all", h.synth.calls.last())
        assertEquals(setOf(60), h.st.expectedNow)
    }

    @Test fun freePlayAdvancesOnCorrectNotesAndPassesAtEnd() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.tap(60)
        assertEquals(TargetStatus.HIT, h.st.targets[0])
        assertEquals(setOf(62), h.st.expectedNow)
        assertEquals(1, h.st.streak)
        h.tap(62); h.tap(64)
        assertTrue(h.st.passedPhase)
        assertFalse(h.st.running)
        assertEquals(Phase.FREE_PLAY, h.st.phase)
        assertEquals(100, h.st.accuracyPercent)
        assertEquals(3, h.st.streak)
    }

    @Test fun wrongNoteCoachesAndResetsStreak() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.tap(60)
        h.press(65)
        assertEquals(setOf(65), h.st.wrongNotes)
        assertEquals(0, h.st.streak)
        assertEquals("Expected ${Notes.name(62, false)}, you played ${Notes.name(65, false)}", h.st.message)
        assertEquals(TargetStatus.ACTIVE, h.st.targets[1])
        h.release(65)
        assertTrue(h.st.wrongNotes.isEmpty())
        assertEquals(Phase.FREE_PLAY, h.st.phase)
    }

    @Test fun coachingUsesSolfegeWhenSelected() {
        Notes.naming = NoteNaming.SOLFEGE
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.press(65)
        assertEquals("Expected Do, you played Fa", h.st.message)
    }

    @Test fun secondConsecutiveMistakeShowsStrongerHint() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.press(65)
        assertTrue(h.st.message.startsWith("Expected"))
        h.press(67)
        assertTrue(h.st.message, h.st.message.startsWith("Hint: play ${Notes.name(60, false)}"))
        assertTrue(h.st.message.contains("finger 1"))
        assertEquals(setOf(60), h.st.expectedNow)
        h.tap(60)
        assertEquals("", h.st.message)
    }

    @Test fun mistakesLowerFreePlayAccuracy() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.press(65); h.tap(60); h.tap(62); h.tap(64)
        assertTrue(h.st.passedPhase)
        assertEquals(67, h.st.accuracyPercent) // 2 of 3 targets were clean
    }

    @Test fun twoHandGroupAcceptsAnyOrderAndRepeatsAreIgnored() {
        val notes = listOf(
            NoteEvent(48, 0.0, 1.0, Hand.LEFT, 5),
            NoteEvent(60, 0.0, 1.0, Hand.RIGHT, 1),
            NoteEvent(64, 1.0, 1.0, Hand.RIGHT, 3),
        )
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        assertEquals(setOf(48, 60), h.st.expectedNow)
        assertEquals(TargetStatus.ACTIVE, h.st.targets[0])
        assertEquals(TargetStatus.ACTIVE, h.st.targets[1])
        h.tap(60)
        assertEquals(TargetStatus.HIT, h.st.targets[1])
        assertEquals(setOf(48), h.st.expectedNow)
        h.tap(60) // already played in this group: no mistake
        assertTrue(h.st.wrongNotes.isEmpty())
        assertEquals(TargetStatus.PENDING, h.st.targets[2])
        h.tap(48)
        assertEquals(setOf(64), h.st.expectedNow)
        h.tap(64)
        assertTrue(h.st.passedPhase)
    }

    @Test fun nextFromFreePlayRequiresPassing() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.session.next()
        assertEquals(Phase.FREE_PLAY, h.st.phase)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        assertEquals(Phase.TEMPO, h.st.phase)
        assertEquals(50, h.st.tempoPercent)
    }

    @Test fun retryInFreePlayRestartsAndCountsAttempt() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.tap(60)
        h.session.retry()
        assertEquals(2, h.st.attempt)
        assertEquals(setOf(60), h.st.expectedNow)
        assertEquals(0, h.st.streak)
    }

    @Test fun listenAgainKeepsFreePlayProgress() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.tap(60)
        h.session.listenAgain()
        assertEquals(Phase.LISTEN, h.st.phase)
        h.advanceMs(1700)
        assertEquals(Phase.FREE_PLAY, h.st.phase)
        assertEquals(setOf(62), h.st.expectedNow)
        assertEquals(TargetStatus.HIT, h.st.targets[0])
    }

    @Test fun tempoCountInThenPerfectRungPassesAndLadderAdvances() {
        val notes = cde()
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        assertEquals(Phase.TEMPO, h.st.phase)
        assertEquals(4, h.st.countInBeats)
        assertTrue(h.st.currentBeat < 0)
        h.advanceMs(1) // 50% of 120 = 60 bpm => 1 beat = 1000 ms
        assertEquals(listOf(true), h.clicks.clicks) // accent on first count-in beat
        h.runToBeat(-2.0)
        assertEquals(2, h.st.countInBeats)
        h.runToBeat(0.0)
        assertEquals(0, h.st.countInBeats)
        assertEquals(listOf(true, false, false, false, true), h.clicks.clicks.take(5))
        playRung(h, notes)
        assertTrue(h.st.passedPhase)
        assertEquals(100, h.st.accuracyPercent)
        assertEquals(Phase.TEMPO, h.st.phase)
        assertFalse(h.st.running)
        h.session.next()
        assertEquals(70, h.st.tempoPercent)
        assertEquals(4, h.st.countInBeats)
        assertFalse(h.st.passedPhase)
    }

    @Test fun finalRungPassGivesThreeStarsAndResult() {
        val notes = cde()
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        for (expected in listOf(50, 70, 85, 100)) {
            assertEquals(expected, h.st.tempoPercent)
            playRung(h, notes)
            assertTrue(h.st.passedPhase)
            if (expected != 100) h.session.next()
        }
        assertEquals(Phase.RESULT, h.st.phase)
        assertEquals(3, h.st.stars)
        h.session.next() // no-op in RESULT
        assertEquals(Phase.RESULT, h.st.phase)
    }

    @Test fun lateNotesGetHalfCreditAndTwoStarsWorthOfScoreStillPasses() {
        val notes = cde()
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        // 60 bpm: window 0.35 beat = 350 ms; play each note 500 ms (0.5 beat) late => EARLY_OR_LATE
        for (n in notes) { h.runToBeat(n.startBeat + 0.5); h.tap(n.midi) }
        h.advanceMs(4000)
        assertEquals(listOf(TargetStatus.EARLY_OR_LATE, TargetStatus.EARLY_OR_LATE, TargetStatus.EARLY_OR_LATE), h.st.targets)
        assertEquals(50, h.st.accuracyPercent)
        assertFalse(h.st.passedPhase)
        assertEquals(Phase.TEMPO, h.st.phase)
        assertEquals(0, h.st.stars)
    }

    @Test fun mixOfHitMissedAndLateIsWeighted() {
        val notes = cde()
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        h.runToBeat(0.0); h.tap(60)                 // HIT
        h.runToBeat(1.5); h.tap(62)                 // 0.5 beat late => EARLY_OR_LATE
        h.advanceMs(4000)                           // 64 never played => MISSED
        assertEquals(
            listOf(TargetStatus.HIT, TargetStatus.EARLY_OR_LATE, TargetStatus.MISSED),
            h.st.targets,
        )
        assertEquals(50, h.st.accuracyPercent) // (1 + 0.5) / 3
        assertFalse(h.st.passedPhase)
        h.session.next() // not passed: stays
        assertEquals(50, h.st.tempoPercent)
        h.session.retry()
        assertEquals(2, h.st.attempt)
        assertEquals(50, h.st.tempoPercent)
        assertEquals(4, h.st.countInBeats)
    }

    @Test fun missedTargetsAreMarkedWhilePlaying() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        h.runToBeat(0.5) // window of first note (0.35) has passed
        assertEquals(TargetStatus.MISSED, h.st.targets[0])
        assertTrue(h.st.message.startsWith("Missed"))
        assertEquals(0, h.st.streak)
    }

    @Test fun wrongNotesInTempoAreFlaggedAndPenalised() {
        val notes = cde()
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        h.runToBeat(0.0)
        h.press(70)
        assertEquals(setOf(70), h.st.wrongNotes)
        h.release(70)
        h.tap(60)
        h.runToBeat(1.0); h.tap(62)
        h.runToBeat(2.0); h.tap(64)
        h.advanceMs(4000)
        assertEquals(92, h.st.accuracyPercent) // (3 - 0.25) / 3
    }

    @Test fun strayKeyDuringCountInIsIgnored() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        h.advanceMs(500)
        h.press(70)
        assertTrue(h.st.wrongNotes.isEmpty())
    }

    @Test fun repeatedNotePicksClosestTarget() {
        val notes = listOf(
            NoteEvent(60, 0.0, 1.0), NoteEvent(60, 1.0, 1.0), NoteEvent(60, 2.0, 1.0),
        )
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        h.tap(60); h.tap(60); h.tap(60)
        h.session.next()
        for (n in notes) { h.runToBeat(n.startBeat); h.tap(60) }
        h.advanceMs(4000)
        assertTrue(h.st.passedPhase)
        assertEquals(100, h.st.accuracyPercent)
    }

    @Test fun hugeTimeJumpDoesNotSkipAheadOrCrash() {
        val h = harnessFor(melodyLesson(cde()))
        h.session.start()
        h.session.tick(h.now)
        h.now += 3_600_000_000_000L // app paused for an hour
        h.session.tick(h.now)
        assertEquals(Phase.LISTEN, h.st.phase)
        assertTrue(h.st.currentBeat < 1.0)
        h.session.tick(h.now - 5_000_000_000L) // clock going backwards is tolerated
        assertTrue(h.st.currentBeat < 1.0)
    }

    @Test fun firstTickOnlyEstablishesTimeBase() {
        val s = FakeSynth(); val c = FakeClicks()
        val session = DefaultSessionFactory.create(melodyLesson(cde()), s, c)
        session.start()
        session.tick(9_000_000_000_000L)
        assertEquals(0.0, session.state.value.currentBeat, 1e-9)
    }

    @Test fun stopSilencesSynthAndFreezesSession() {
        val h = harnessFor(melodyLesson(cde()))
        h.session.start()
        h.advanceMs(100)
        h.session.stop()
        assertEquals("all", h.synth.calls.last())
        assertFalse(h.st.running)
        val beat = h.st.currentBeat
        h.advanceMs(500)
        assertEquals(beat, h.st.currentBeat, 0.0)
    }

    @Test fun keysAreEchoedAndReleaseSilencesThem() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.synth.calls.clear()
        h.press(60); h.release(60)
        assertEquals(listOf("on:60", "off:60"), h.synth.calls)
    }

    @Test fun releaseWithoutPressIsHarmless() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.release(72)
        assertEquals(Phase.FREE_PLAY, h.st.phase)
        assertTrue(h.st.wrongNotes.isEmpty())
    }

    @Test fun wrongFlashExpiresWithTime() {
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.session.tick(h.now)
        h.press(70)
        assertEquals(setOf(70), h.st.wrongNotes)
        h.advanceMs(1000)
        assertTrue(h.st.wrongNotes.isEmpty())
    }

    @Test fun solfegeNamesInTempoWrongMessage() {
        Notes.naming = NoteNaming.SOLFEGE
        val h = harnessFor(melodyLesson(cde()))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        h.runToBeat(0.0)
        h.press(65)
        assertEquals("Expected Do, you played Fa", h.st.message)
    }

    @Test fun retryFromResultReplaysFinalRung() {
        val notes = cde()
        val h = harnessFor(melodyLesson(notes))
        toFreePlay(h)
        h.tap(60); h.tap(62); h.tap(64)
        h.session.next()
        for (i in 0..3) { playRung(h, notes); if (i < 3) h.session.next() }
        assertEquals(Phase.RESULT, h.st.phase)
        h.session.retry()
        assertEquals(Phase.TEMPO, h.st.phase)
        assertEquals(100, h.st.tempoPercent)
        assertEquals(2, h.st.attempt)
        assertEquals(0, h.st.stars)
    }

    @Test fun timingWindowIsConfigurable() {
        val session = MelodySession(melodyLesson(cde()), FakeSynth(), FakeClicks())
        assertEquals(0.35, session.timingWindowBeats, 0.0)
        session.timingWindowBeats = 0.2
        assertEquals(0.2, session.timingWindowBeats, 0.0)
    }

    @Test fun strictnessMapsToProgressivelyTighterWindows() {
        val easy = Scoring.windowForStrictness(0)
        val normal = Scoring.windowForStrictness(1)
        val strict = Scoring.windowForStrictness(2)
        assertTrue(easy > normal && normal > strict)
        assertEquals(Scoring.DEFAULT_WINDOW_BEATS, normal, 0.0)
        assertEquals(normal, Scoring.windowForStrictness(99), 0.0)
    }
}
