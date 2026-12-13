package com.pianotutor.engine

import com.pianotutor.engine.audio.SynthMixer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlin.math.abs
import org.junit.Test

class SynthMixerTest {
    private val rate = 48000
    private val buf = FloatArray(240)

    private fun peak(m: SynthMixer, chunks: Int): Float {
        var p = 0f
        repeat(chunks) { m.render(buf, buf.size); p = maxOf(p, buf.maxOf { abs(it) }) }
        return p
    }

    @Test fun silentWhenIdle() {
        val m = SynthMixer(rate)
        assertTrue(m.isIdle)
        assertEquals(0f, peak(m, 2), 0f)
    }

    @Test fun noteProducesSoundAndFadesAfterRelease() {
        val m = SynthMixer(rate)
        m.noteOn(60, 90)
        assertTrue(peak(m, 20) > 0.01f)
        m.noteOff(60)
        peak(m, 400) // 2 s
        assertTrue(m.isIdle)
    }

    @Test fun neverExceedsFullScaleAndCapsVoices() {
        val m = SynthMixer(rate)
        for (n in 40 until 70) m.noteOn(n, 127)
        assertTrue(m.activeVoices <= SynthMixer.MAX_VOICES)
        assertTrue(peak(m, 50) <= 1f)
    }

    @Test fun clickMakesSoundThenEnds() {
        val m = SynthMixer(rate)
        m.click(true)
        assertTrue(peak(m, 2) > 0.05f)
        peak(m, 20)
        assertTrue(m.isIdle)
    }

    @Test fun allNotesOffSilences() {
        val m = SynthMixer(rate)
        m.noteOn(60, 100); m.noteOn(64, 100)
        peak(m, 5)
        m.allNotesOff()
        peak(m, 200)
        assertTrue(m.isIdle)
    }
}
