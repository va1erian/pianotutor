package com.pianotutor.engine.audio

import kotlin.math.abs
import kotlin.math.tanh

/** Transparent below [KNEE], smoothly saturating towards +-1 above it (no hard clipping). */
object SoftLimiter {
    private const val KNEE = 0.6f

    fun process(x: Float): Float {
        val a = abs(x)
        if (a <= KNEE) return x
        val room = 1f - KNEE
        val y = KNEE + room * tanh(((a - KNEE) / room).toDouble()).toFloat()
        return if (x < 0f) -y else y
    }
}
