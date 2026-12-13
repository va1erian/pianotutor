package com.pianotutor.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.pianotutor.engine.AudioOutput
import com.pianotutor.engine.AudioOutputFactory

/** Low-latency float stereo AudioTrack at the device's native rate. */
class AndroidAudioOutput private constructor(private val track: AudioTrack, override val sampleRate: Int) : AudioOutput {

    override fun play() = track.play()

    override fun pauseAndFlush() {
        track.pause()
        track.flush()
    }

    override fun write(stereo: FloatArray, frames: Int): Boolean =
        track.write(stereo, 0, frames * 2, AudioTrack.WRITE_BLOCKING) >= 0

    override fun close() {
        runCatching { track.stop() }
        runCatching { track.release() }
    }

    companion object Factory : AudioOutputFactory {
        override fun open(): AudioOutput? {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            val rate = nativeRate()
            return createTrack(rate)?.let { AndroidAudioOutput(it, rate) }
        }

        private fun nativeRate(): Int {
            val r = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
            return if (r in 22050..96000) r else 48000
        }

        private fun createTrack(rate: Int): AudioTrack? = try {
            val chunkBytes = rate / 200 * 2 * 4
            val minBytes = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBytes, chunkBytes * 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
            if (track.state == AudioTrack.STATE_INITIALIZED) track else { track.release(); null }
        } catch (_: Exception) {
            null
        }
    }
}
