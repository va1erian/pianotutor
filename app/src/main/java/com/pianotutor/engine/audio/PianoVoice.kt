package com.pianotutor.engine.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.abs

/**
 * One note of the additive piano-like synth. Each partial is a cheap complex-rotation oscillator
 * with its own exponential decay (higher partials die faster, low notes ring longer), a short
 * attack ramp avoids clicks, and release is an exponential fade. Not thread-safe: owned by [SynthMixer].
 */
internal class PianoVoice(private val sampleRate: Int) {
    var active = false
        private set
    var midi = -1
        private set
    var startSeq = 0L
        private set
    val releasing: Boolean get() = relMul < 1.0

    private val re = DoubleArray(MAX_PARTIALS)
    private val im = DoubleArray(MAX_PARTIALS)
    private val cosW = DoubleArray(MAX_PARTIALS)
    private val sinW = DoubleArray(MAX_PARTIALS)
    private val amp = DoubleArray(MAX_PARTIALS)
    private val decay = DoubleArray(MAX_PARTIALS)
    private var partials = 0
    private var gain = 0.0
    private var attack = 0.0
    private val attackStep = 1.0 / (ATTACK_SECONDS * sampleRate)
    private var relGain = 1.0
    private var relMul = 1.0
    private var env = FloatArray(512)

    fun start(midiNote: Int, velocity: Int, seq: Long) {
        active = true
        midi = midiNote
        startSeq = seq
        attack = 0.0
        relGain = 1.0
        relMul = 1.0
        val v = (velocity.coerceIn(1, 127)) / 127.0
        gain = 0.06 + 0.22 * v.pow(1.2)
        val f0 = 440.0 * 2.0.pow((midiNote - 69) / 12.0)
        val t60 = (9.0 * 2.0.pow(-(midiNote - 21) / 24.0)).coerceIn(1.0, 9.0)
        val hammer = 0.5 + 0.45 * v
        var n = 0
        var sum = 0.0
        for (k in 1..MAX_PARTIALS) {
            val f = f0 * k * sqrt(1.0 + INHARMONICITY * k * k)
            if (f >= sampleRate * 0.45) break
            val strike = 0.3 + 0.7 * abs(sin(PI * k * 0.12))
            val a = strike * hammer.pow((k - 1).toDouble()) / k.toDouble().pow(1.1)
            amp[n] = a
            sum += a
            val w = 2.0 * PI * f / sampleRate
            cosW[n] = cos(w)
            sinW[n] = sin(w)
            re[n] = 1.0
            im[n] = 0.0
            val t60k = t60 / (1.0 + 0.8 * (k - 1))
            decay[n] = exp(-6.907755 / (t60k * sampleRate))
            n++
        }
        partials = n
        if (sum > 0.0) for (p in 0 until n) amp[p] /= sum
    }

    /** Starts the release fade with time constant [tauSeconds]; a shorter request overrides a longer one. */
    fun release(tauSeconds: Double) {
        if (!active) return
        relMul = minOf(relMul, exp(-1.0 / (tauSeconds * sampleRate)))
    }

    fun kill() { active = false }

    /** Approximate current loudness, used to pick a voice to steal. */
    fun level(): Double = if (active && partials > 0) relGain * gain * amp[0] else 0.0

    /** Adds [frames] samples to [out]. */
    fun render(out: FloatArray, frames: Int) {
        if (!active) return
        if (env.size < frames) env = FloatArray(frames)
        val env = env
        var att = attack
        var rg = relGain
        val rm = relMul
        for (i in 0 until frames) {
            if (att < 1.0) { att += attackStep; if (att > 1.0) att = 1.0 }
            rg *= rm
            env[i] = (att * rg * gain).toFloat()
        }
        attack = att
        relGain = rg
        for (p in 0 until partials) {
            var r = re[p]
            var m = im[p]
            val c = cosW[p]
            val s = sinW[p]
            var a = amp[p]
            val d = decay[p]
            for (i in 0 until frames) {
                val nr = r * c - m * s
                m = r * s + m * c
                r = nr
                out[i] += (m * a).toFloat() * env[i]
                a *= d
            }
            val mag = sqrt(r * r + m * m)
            if (mag > 0.0) { r /= mag; m /= mag }
            re[p] = r
            im[p] = m
            amp[p] = a
        }
        if (partials == 0 || rg * gain * amp[0] < SILENCE) active = false
    }

    companion object {
        const val MAX_PARTIALS = 10
        private const val ATTACK_SECONDS = 0.002
        private const val INHARMONICITY = 0.0002
        private const val SILENCE = 2e-5
    }
}
