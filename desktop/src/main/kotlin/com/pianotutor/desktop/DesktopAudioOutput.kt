package com.pianotutor.desktop

import com.pianotutor.engine.AudioOutput
import com.pianotutor.engine.AudioOutputFactory
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

/** 16-bit stereo Java Sound line with the smallest buffer the mixer accepts, for low key-to-sound delay. */
class DesktopAudioOutput private constructor(private val line: SourceDataLine, override val sampleRate: Int) : AudioOutput {
    private var bytes = ByteArray(0)

    /** Size of the line's buffer in milliseconds: the upper bound of the delay added by Java Sound itself. */
    val bufferMillis: Int get() = line.bufferSize * 1000 / (sampleRate * FRAME_BYTES)

    override fun play() = line.start()

    override fun pauseAndFlush() {
        line.stop()
        line.flush()
    }

    override fun write(stereo: FloatArray, frames: Int): Boolean {
        val samples = frames * 2
        if (bytes.size < samples * 2) bytes = ByteArray(samples * 2)
        for (i in 0 until samples) {
            val v = (stereo[i].coerceIn(-1f, 1f) * 32767f).toInt()
            bytes[2 * i] = v.toByte()
            bytes[2 * i + 1] = (v shr 8).toByte()
        }
        return line.write(bytes, 0, samples * 2) == samples * 2 && line.isOpen
    }

    override fun close() {
        runCatching { line.stop() }
        runCatching { line.close() }
    }

    companion object Factory : AudioOutputFactory {
        private const val RATE = 48000
        private const val FRAME_BYTES = 4
        /** Requested buffer sizes in milliseconds, smallest first; the first one the mixer opens is used. */
        private val BUFFER_MS = intArrayOf(20, 30, 40, 60, 100)

        override fun open(): AudioOutput? = openLine()

        fun openLine(): DesktopAudioOutput? {
            Thread.currentThread().priority = Thread.MAX_PRIORITY
            val format = AudioFormat(RATE.toFloat(), 16, 2, true, false)
            for (ms in BUFFER_MS) {
                val line = try {
                    AudioSystem.getSourceDataLine(format).also { it.open(format, RATE * FRAME_BYTES * ms / 1000) }
                } catch (_: Exception) {
                    continue
                }
                return DesktopAudioOutput(line, RATE)
            }
            return null
        }
    }
}
