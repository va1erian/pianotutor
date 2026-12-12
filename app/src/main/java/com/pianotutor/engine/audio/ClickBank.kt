package com.pianotutor.engine.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Pre-rendered metronome clicks (accented and normal) that can overlap. Not thread-safe. */
internal class ClickBank(sampleRate: Int) {
    private val normal = render(sampleRate, 1000.0, 0.45f)
    private val accent = render(sampleRate, 1600.0, 0.75f)
    private val slotBuf = arrayOfNulls<FloatArray>(SLOTS)
    private val slotPos = IntArray(SLOTS)

    val isIdle: Boolean get() = slotBuf.all { it == null }

    fun trigger(isAccent: Boolean) {
        var slot = slotBuf.indexOfFirst { it == null }
        if (slot < 0) slot = slotPos.indices.maxByOrNull { slotPos[it] } ?: 0
        slotBuf[slot] = if (isAccent) accent else normal
        slotPos[slot] = 0
    }

    fun clear() { slotBuf.fill(null) }

    fun render(out: FloatArray, frames: Int) {
        for (s in 0 until SLOTS) {
            val buf = slotBuf[s] ?: continue
            var pos = slotPos[s]
            val n = minOf(frames, buf.size - pos)
            for (i in 0 until n) out[i] += buf[pos + i]
            pos += n
            if (pos >= buf.size) slotBuf[s] = null else slotPos[s] = pos
        }
    }

    private companion object {
        const val SLOTS = 4

        fun render(sampleRate: Int, freq: Double, level: Float): FloatArray {
            val n = (0.04 * sampleRate).toInt()
            return FloatArray(n) { i ->
                val t = i.toDouble() / sampleRate
                val attack = minOf(1.0, t / 0.0005)
                val body = sin(2 * PI * freq * t) + 0.4 * sin(2 * PI * freq * 2.7 * t)
                (body * exp(-t / 0.007) * attack * level).toFloat()
            }
        }
    }
}
