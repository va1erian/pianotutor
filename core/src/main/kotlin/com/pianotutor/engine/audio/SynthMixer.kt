package com.pianotutor.engine.audio

/**
 * Pure (Android-free) polyphonic mixer: up to [MAX_VOICES] piano voices plus metronome clicks,
 * rendered to a mono float buffer with a soft limiter. All methods must be called from one thread
 * (the audio thread); [com.pianotutor.engine.AudioEngine] marshals calls onto it.
 */
class SynthMixer(val sampleRate: Int) {
    private val voices = Array(MAX_VOICES) { PianoVoice(sampleRate) }
    private val clicks = ClickBank(sampleRate)
    private var seq = 0L

    val activeVoices: Int get() = voices.count { it.active }
    val isIdle: Boolean get() = clicks.isIdle && voices.none { it.active }

    fun noteOn(midi: Int, velocity: Int) {
        if (midi !in 0..127) return
        // Re-striking a sounding key: quickly damp the old string.
        for (v in voices) if (v.active && v.midi == midi && !v.releasing) v.release(RETRIGGER_TAU)
        val voice = voices.firstOrNull { !it.active } ?: stealVoice()
        voice.start(midi, velocity, ++seq)
    }

    fun noteOff(midi: Int) {
        for (v in voices) if (v.active && v.midi == midi && !v.releasing) v.release(RELEASE_TAU)
    }

    fun allNotesOff() {
        for (v in voices) if (v.active) v.release(ALL_OFF_TAU)
        clicks.clear()
    }

    fun click(accent: Boolean) = clicks.trigger(accent)

    /** Overwrites the first [frames] samples of [out] with the mixed signal. */
    fun render(out: FloatArray, frames: Int) {
        out.fill(0f, 0, frames)
        for (v in voices) v.render(out, frames)
        clicks.render(out, frames)
        for (i in 0 until frames) out[i] = SoftLimiter.process(out[i])
    }

    private fun stealVoice(): PianoVoice {
        val releasing = voices.filter { it.releasing }
        val pool = if (releasing.isNotEmpty()) releasing else voices.asList()
        return if (releasing.isNotEmpty()) pool.minBy { it.level() } else pool.minBy { it.startSeq }
    }

    companion object {
        const val MAX_VOICES = 16
        private const val RELEASE_TAU = 0.06
        private const val RETRIGGER_TAU = 0.01
        private const val ALL_OFF_TAU = 0.04
    }
}
