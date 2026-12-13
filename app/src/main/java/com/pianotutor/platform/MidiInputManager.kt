package com.pianotutor.platform

import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.pianotutor.engine.InputHub
import com.pianotutor.engine.KeyEvent
import com.pianotutor.engine.MidiInput
import com.pianotutor.engine.MidiStatus
import com.pianotutor.engine.midi.MidiParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Opens every MIDI device that can send us data (USB keyboards, Bluetooth LE MIDI, ...), follows hot-plug,
 * and publishes note on/off to [InputHub]. Sustain pedal and other controllers are ignored.
 * Safe on devices without MIDI support: [status] then reports `supported = false`.
 * start() and stop() are expected on the main thread.
 */
class MidiInputManager(context: Context) : MidiInput {

    private val appContext = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val midiManager: MidiManager? =
        if (appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_MIDI))
            appContext.getSystemService(Context.MIDI_SERVICE) as? MidiManager
        else null

    private val _status = MutableStateFlow(MidiStatus(supported = midiManager != null, deviceNames = emptyList(), connected = false))
    override val status: StateFlow<MidiStatus> = _status.asStateFlow()

    private val emitLock = Any()
    private val open = LinkedHashMap<Int, OpenDevice>()   // main thread only
    private val opening = HashSet<Int>()                  // main thread only
    private var started = false

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) { if (started) tryOpen(device) }
        override fun onDeviceRemoved(device: MidiDeviceInfo) { closeDevice(device.id) }
    }

    override fun start() {
        val mm = midiManager ?: return
        if (started) return
        started = true
        registerCallback(mm)
        for (info in currentDevices(mm)) tryOpen(info)
    }

    override fun stop() {
        val mm = midiManager ?: return
        if (!started) return
        started = false
        runCatching { mm.unregisterDeviceCallback(deviceCallback) }
        opening.clear()
        for (id in open.keys.toList()) closeDevice(id)
    }

    /** API 33+ uses the transport/executor overload; the Handler overload was deprecated there. */
    private fun registerCallback(mm: MidiManager) {
        if (Build.VERSION.SDK_INT >= 33) {
            mm.registerDeviceCallback(MidiManager.TRANSPORT_MIDI_BYTE_STREAM, { r -> handler.post(r) }, deviceCallback)
        } else {
            @Suppress("DEPRECATION")
            mm.registerDeviceCallback(deviceCallback, handler)
        }
    }

    @Suppress("DEPRECATION")
    private fun currentDevices(mm: MidiManager): Collection<MidiDeviceInfo> =
        if (Build.VERSION.SDK_INT >= 33) mm.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM)
        else mm.devices.asList()

    private fun tryOpen(info: MidiDeviceInfo) {
        val mm = midiManager ?: return
        if (info.outputPortCount == 0 || info.type == MidiDeviceInfo.TYPE_VIRTUAL) return
        val id = info.id
        if (id in open || !opening.add(id)) return
        try {
            mm.openDevice(info, { device -> onOpened(info, device) }, handler)
        } catch (_: Exception) {
            opening.remove(id)
        }
    }

    private fun onOpened(info: MidiDeviceInfo, device: MidiDevice?) {
        val id = info.id
        val wanted = opening.remove(id)
        if (device == null) return
        if (!started || !wanted || id in open) {
            runCatching { device.close() }
            return
        }
        val entry = OpenDevice(device, deviceName(info))
        for (port in 0 until info.outputPortCount) {
            val p = runCatching { device.openOutputPort(port) }.getOrNull() ?: continue
            p.connect(entry.receiver)
            entry.ports += p
        }
        if (entry.ports.isEmpty()) {
            runCatching { device.close() }
            return
        }
        open[id] = entry
        publishStatus()
    }

    private fun closeDevice(id: Int) {
        opening.remove(id)
        val entry = open.remove(id) ?: return
        entry.close()
        publishStatus()
    }

    private fun publishStatus() {
        val names = open.values.map { it.name }
        _status.value = MidiStatus(supported = midiManager != null, deviceNames = names, connected = names.isNotEmpty())
    }

    private fun deviceName(info: MidiDeviceInfo): String {
        val p = info.properties
        return p.getString(MidiDeviceInfo.PROPERTY_NAME)?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(p.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER), p.getString(MidiDeviceInfo.PROPERTY_PRODUCT))
                .joinToString(" ").ifBlank { "MIDI device ${info.id}" }
    }

    private fun emit(note: Int, velocity: Int, down: Boolean) {
        synchronized(emitLock) { InputHub.emit(KeyEvent(note, velocity, down, System.nanoTime())) }
    }

    private inner class OpenDevice(private val device: MidiDevice, val name: String) {
        val ports = ArrayList<MidiOutputPort>()
        private val held = HashSet<Int>()
        private val parser = MidiParser(
            onNote = { _, note, velocity, down ->
                synchronized(held) { if (down) held.add(note) else held.remove(note) }
                emit(note, velocity, down)
            },
            onAllNotesOff = { releaseHeld() },
        )
        val receiver = object : MidiReceiver() {
            override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                synchronized(parser) { parser.feed(msg, offset, count) }
            }
        }

        private fun releaseHeld() {
            val notes = synchronized(held) { held.toList().also { held.clear() } }
            for (n in notes) emit(n, 0, false)
        }

        fun close() {
            for (p in ports) runCatching { p.disconnect(receiver); p.close() }
            ports.clear()
            runCatching { device.close() }
            releaseHeld()
        }
    }
}
