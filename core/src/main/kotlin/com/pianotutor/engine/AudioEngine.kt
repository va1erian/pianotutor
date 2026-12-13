package com.pianotutor.engine

import com.pianotutor.engine.audio.SynthMixer
import java.util.concurrent.ConcurrentLinkedQueue

/** A platform PCM output stream (AudioTrack on Android, a Java Sound line on desktop). Used from the audio thread only. */
interface AudioOutput {
    val sampleRate: Int
    /** Starts or resumes playback. */
    fun play()
    /** Pauses playback and drops whatever is still buffered. */
    fun pauseAndFlush()
    /** Blocking write of [frames] interleaved stereo frames from [stereo]. Returns false when the stream failed. */
    fun write(stereo: FloatArray, frames: Int): Boolean
    fun close()
}

/** Opens the platform output. Called on the audio thread, so it may also raise that thread's priority. Null on failure. */
fun interface AudioOutputFactory {
    fun open(): AudioOutput?
}

/**
 * Low-latency polyphonic piano-like synth plus metronome click on one [AudioOutput].
 *
 * Any thread may call the public methods; they enqueue commands that the mixing thread applies at the
 * start of its next (about 5 ms) buffer. The audio thread starts lazily on first use, sleeps after
 * [IDLE_SLEEP_SECONDS] of silence and wakes instantly on the next command. [release] frees the audio
 * resources; a later call transparently starts them again.
 */
class AudioEngine(private val outputs: AudioOutputFactory) : NoteSynth, ClickPlayer {

    private class Cmd(val type: Int, val a: Int = 0, val b: Int = 0)

    private val queue = ConcurrentLinkedQueue<Cmd>()
    private val lifecycle = Any()
    @Volatile private var mixer: MixerThread? = null
    private var failedAtMs = 0L

    /** Master mute: new notes and clicks are dropped and sounding notes are cut. Note-offs still pass. */
    @Volatile var muted: Boolean = false
        set(value) {
            field = value
            if (value) { queue.clear(); submit(Cmd(ALL_OFF)) }
        }

    override fun noteOn(midi: Int, velocity: Int) = submit(Cmd(NOTE_ON, midi, velocity))
    override fun noteOff(midi: Int) = submit(Cmd(NOTE_OFF, midi))
    override fun allNotesOff() = submit(Cmd(ALL_OFF))
    override fun click(accent: Boolean) = submit(Cmd(CLICK, if (accent) 1 else 0))

    override fun release() {
        val t: MixerThread?
        synchronized(lifecycle) {
            t = mixer
            mixer = null
            failedAtMs = 0L
            queue.clear()
        }
        t?.shutdown()
    }

    private fun submit(cmd: Cmd) {
        if (muted && (cmd.type == NOTE_ON || cmd.type == CLICK)) return
        queue.add(cmd)
        val t = mixer ?: startMixer() ?: return
        t.wake()
    }

    private fun startMixer(): MixerThread? = synchronized(lifecycle) {
        mixer ?: if (failedAtMs != 0L && System.currentTimeMillis() - failedAtMs < RETRY_MS) null else MixerThread().also { mixer = it; it.start() }
    }

    private inner class MixerThread : Thread("PianoTutor-Audio") {
        private val monitor = Object()
        @Volatile private var running = true
        @Volatile private var sleeping = false

        init { isDaemon = true }

        fun wake() {
            if (sleeping) synchronized(monitor) { monitor.notifyAll() }
        }

        fun shutdown() {
            running = false
            synchronized(monitor) { monitor.notifyAll() }
        }

        override fun run() {
            val track = try { outputs.open() } catch (_: Exception) { null }
            if (track == null) {
                synchronized(lifecycle) { if (mixer === this) { failedAtMs = System.currentTimeMillis(); mixer = null } }
                return
            }
            try {
                loop(track, SynthMixer(track.sampleRate), track.sampleRate)
            } catch (_: RuntimeException) {
                // Track error (e.g. device change): fall through so the next command starts a fresh mixer.
            } finally {
                synchronized(lifecycle) { if (mixer === this) mixer = null }
                runCatching { track.close() }
            }
        }

        private fun loop(track: AudioOutput, synth: SynthMixer, rate: Int) {
            val chunk = rate / 200 // 5 ms
            val mono = FloatArray(chunk)
            val stereo = FloatArray(chunk * 2)
            val idleLimit = IDLE_SLEEP_SECONDS * rate / chunk
            var idleChunks = 0
            track.play()
            while (running) {
                var cmd = queue.poll()
                while (cmd != null) {
                    when (cmd.type) {
                        NOTE_ON -> synth.noteOn(cmd.a, cmd.b)
                        NOTE_OFF -> synth.noteOff(cmd.a)
                        ALL_OFF -> synth.allNotesOff()
                        CLICK -> synth.click(cmd.a != 0)
                    }
                    cmd = queue.poll()
                }
                if (synth.isIdle && queue.isEmpty()) {
                    if (++idleChunks > idleLimit) {
                        idleChunks = 0
                        if (!sleepUntilCommand(track)) return
                        continue
                    }
                } else idleChunks = 0
                synth.render(mono, chunk)
                for (i in 0 until chunk) {
                    stereo[2 * i] = mono[i]
                    stereo[2 * i + 1] = mono[i]
                }
                if (!track.write(stereo, chunk)) return
            }
        }

        /** Pauses the stream until a command arrives. Returns false if the thread should end. */
        private fun sleepUntilCommand(track: AudioOutput): Boolean {
            track.pauseAndFlush()
            synchronized(monitor) {
                sleeping = true
                try {
                    while (running && queue.isEmpty()) monitor.wait()
                } catch (_: InterruptedException) {
                    return false
                } finally {
                    sleeping = false
                }
            }
            if (!running) return false
            track.play()
            return true
        }
    }

    private companion object {
        const val NOTE_ON = 0
        const val NOTE_OFF = 1
        const val ALL_OFF = 2
        const val CLICK = 3
        const val IDLE_SLEEP_SECONDS = 20
        const val RETRY_MS = 2000L
    }
}
