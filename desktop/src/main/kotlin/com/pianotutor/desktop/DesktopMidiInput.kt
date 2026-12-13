package com.pianotutor.desktop

import com.pianotutor.engine.InputHub
import com.pianotutor.engine.KeyEvent
import com.pianotutor.engine.MidiInput
import com.pianotutor.engine.MidiStatus
import com.pianotutor.engine.midi.MidiParser
import com.pianotutor.engine.nowNanos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.sound.midi.MidiDevice
import javax.sound.midi.MidiMessage
import javax.sound.midi.MidiSystem
import javax.sound.midi.Receiver
import javax.sound.midi.Sequencer
import javax.sound.midi.Synthesizer
import javax.sound.midi.Transmitter

/**
 * Opens every hardware MIDI input known to Java Sound and publishes note on/off to [InputHub].
 * Java Sound has no device-change callback, so a daemon thread re-reads the device list every [POLL_MS]
 * to follow plugging and unplugging. Sustain pedal and other controllers are ignored.
 */
class DesktopMidiInput : MidiInput {
    private val _status = MutableStateFlow(MidiStatus(supported = true, deviceNames = emptyList(), connected = false))
    override val status: StateFlow<MidiStatus> = _status.asStateFlow()

    private val lock = Any()
    private val open = LinkedHashMap<String, OpenDevice>() // guarded by lock
    private var poller: Thread? = null                    // guarded by lock

    override fun start() {
        synchronized(lock) {
            if (poller != null) return
            poller = Thread({ pollLoop() }, "PianoTutor-Midi").apply { isDaemon = true; start() }
        }
    }

    override fun stop() {
        val t = synchronized(lock) { poller.also { poller = null } } ?: return
        t.interrupt()
        synchronized(lock) {
            open.values.forEach { it.close() }
            open.clear()
            publishStatus()
        }
    }

    private fun pollLoop() {
        val me = Thread.currentThread()
        try {
            while (synchronized(lock) { poller === me }) {
                runCatching { rescan(me) }
                Thread.sleep(POLL_MS)
            }
        } catch (_: InterruptedException) {
            // stop() was called
        }
    }

    private fun rescan(me: Thread) {
        // Listing devices can be slow, so it runs outside the lock.
        val present = LinkedHashMap<String, MidiDevice.Info>()
        for (info in MidiSystem.getMidiDeviceInfo()) {
            val key = "${info.name}|${info.vendor}|${info.description}"
            var unique = key
            var n = 2
            while (unique in present) unique = "$key#${n++}"
            present[unique] = info
        }
        synchronized(lock) {
            if (poller !== me) return
            var changed = false
            val gone = open.keys.filter { it !in present || !open.getValue(it).isOpen }
            for (key in gone) {
                open.remove(key)?.close()
                changed = true
            }
            for ((key, info) in present) {
                if (key in open) continue
                val entry = tryOpen(info) ?: continue
                open[key] = entry
                changed = true
            }
            if (changed) publishStatus()
        }
    }

    private fun tryOpen(info: MidiDevice.Info): OpenDevice? = try {
        val device = MidiSystem.getMidiDevice(info)
        // maxTransmitters: 0 = output-only port; software sequencers and synthesizers are not keyboards.
        if (device is Sequencer || device is Synthesizer || device.maxTransmitters == 0) null
        else {
            device.open()
            OpenDevice(device, info.name.ifBlank { "MIDI device" }).also { it.connect() }
        }
    } catch (_: Exception) {
        null
    }

    private fun publishStatus() {
        val names = open.values.map { it.name }
        _status.value = MidiStatus(supported = true, deviceNames = names, connected = names.isNotEmpty())
    }

    private class OpenDevice(private val device: MidiDevice, val name: String) {
        private var transmitter: Transmitter? = null
        private val held = HashSet<Int>()
        private val parser = MidiParser(
            onNote = { _, note, velocity, down ->
                synchronized(held) { if (down) held.add(note) else held.remove(note) }
                InputHub.emit(KeyEvent(note, velocity, down, nowNanos()))
            },
            onAllNotesOff = { releaseHeld() },
        )

        val isOpen: Boolean get() = device.isOpen

        fun connect() {
            val t = device.transmitter
            t.receiver = object : Receiver {
                override fun send(message: MidiMessage, timeStamp: Long) {
                    synchronized(parser) { parser.feed(message.message, 0, message.length) }
                }
                override fun close() {}
            }
            transmitter = t
        }

        private fun releaseHeld() {
            val notes = synchronized(held) { held.toList().also { held.clear() } }
            for (n in notes) InputHub.emit(KeyEvent(n, 0, false, nowNanos()))
        }

        fun close() {
            runCatching { transmitter?.close() }
            runCatching { device.close() }
            releaseHeld()
        }
    }

    private companion object {
        const val POLL_MS = 1500L
    }
}
