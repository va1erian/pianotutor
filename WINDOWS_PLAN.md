# Piano Tutor on Windows: plan and alternatives

Draft, 2026-12-13. Effort figures are rough estimates for one developer, not measurements.

> Status: alternative A was chosen and implemented the same day, with one deviation from the phased plan below: the non-UI code lives in a plain Kotlin/JVM `core` module and only the Compose UI is multiplatform (`ui`). See the README for the current structure and build commands.

## Where the code stands today

About 6,800 lines of Kotlin (plus about 1,700 lines of JVM unit tests, none of which reference Android) in one Android module. The Android dependence is concentrated in a few files:

| Group | Files | Windows status |
|---|---|---|
| Pure Kotlin/JVM | `music/`, `content/`, sessions and `Scoring`, `engine/audio/*` (synth DSP), `engine/midi/*` (parsers, importer), `ImportedSongStore` (`java.io.File`), all unit tests | Runs on a desktop JVM unchanged |
| Compose-only UI | `ui/components/*`, most of `ui/screens/*`, `ui/theme` | Compiles under Compose Multiplatform after dependency swaps (lifecycle, navigation) |
| Android-bound | `AudioEngine` (AudioTrack), `MidiInputManager` (`android.media.midi`), `ProgressStore` and `SettingsStore` (SharedPreferences), `MainActivity`, `ImportScreen` (document picker, ContentResolver), `Navigation.kt` (`Uri.encode`) | Needs a Windows implementation: about 700 to 900 lines |

The seams already exist: `NoteSynth`, `ClickPlayer`, `InputHub`, `MidiStatus` and `AppServices` isolate audio, MIDI and storage from the rest.

## Alternatives

### A. Compose Multiplatform desktop (JVM) — recommended

Turn the code into a shared Kotlin Multiplatform module with Android and desktop (JVM) targets, add a thin Windows shell, and package with jpackage (MSI/EXE with a bundled runtime).

- **Reuse:** about 85 to 90 percent, including the tests.
- **Effort:** about 2 to 3 weeks if Java Sound and `javax.sound.midi` are good enough; a native audio or MIDI fallback (risks 1 and 2) adds roughly a week on top.
- **Pros:** one codebase for both platforms; curriculum, scoring and UI stay identical; Android app keeps shipping from the same repo.
- **Cons:** installer is large (bundled JRE, likely 60 to 100 MB); audio and MIDI on the JVM are the weak point (see risks); the build gets more complex.

### B. Compose Multiplatform for web (Wasm), shipped as a PWA

Same shared module, but targeting the browser with Web MIDI for input and Web Audio for sound. Installable from Edge or Chrome as an app; also covers macOS, Linux and ChromeOS.

- **Reuse:** about 70 to 80 percent. Shared code must drop every `java.*` API (`File`, `Thread`, `ConcurrentLinkedQueue`, `System.nanoTime`, `synchronized`), and the synth's real-time loop most likely has to be rewritten as an AudioWorklet.
- **Effort:** about 4 to 6 weeks.
- **Pros:** no installer, no signing, widest reach; Web MIDI handles hot-plug natively.
- **Cons:** largest refactor of the shared code; Web MIDI is absent in Safari and needs a permission prompt; Compose for web is less mature than desktop; tests need migrating off JUnit 4 to run in common code.

### C. Native Windows rewrite (C# with WinUI 3 or WPF)

Re-implement the app in .NET with WASAPI audio (for example through NAudio) and the Windows MIDI APIs.

- **Reuse:** none directly; the Kotlin serves as a specification, translated file by file.
- **Effort:** about 6 to 10 weeks, plus re-creating the tests.
- **Pros:** best audio latency and MIDI device handling; small installer; native look, Store distribution is straightforward.
- **Cons:** two codebases to keep in sync forever (every new lesson, scoring fix or feature is done twice); the custom-drawn piano roll, staff and keyboard must be rebuilt on a different drawing API.

### D. Run the Android APK on Windows — not recommended

- Windows Subsystem for Android was discontinued by Microsoft (end of support announced for March 2025; confirm the date), so it is not a base to build on.
- Third-party emulators (BlueStacks, the Android Studio emulator) generally do not pass USB MIDI devices through to the guest; that would leave only the on-screen keyboard. This should be confirmed with a real keyboard before relying on it either way.
- **Effort:** near zero. **Use:** only as a stopgap demo, never as a product.

### Comparison

| | A. Compose desktop | B. Web / PWA | C. Native .NET | D. Emulator |
|---|---|---|---|---|
| Code reuse | 85–90% | 70–80% | 0% | 100% |
| Effort | 2–3 weeks (+~1 with native fallbacks) | 4–6 weeks | 6–10 weeks | ~0 |
| Audio latency | Not measured; native fallback exists | Not measured; AudioWorklet expected to be adequate | Best | Poor |
| USB MIDI | Works; hot-plug needs checking | Works incl. hot-plug (Chromium) | Best | Probably none |
| Ongoing cost | One codebase | One codebase | Two codebases | None |
| Distribution | MSI/EXE, large | URL | MSI/MSIX/Store, small | n/a |

**Recommendation: A.** It is the cheapest route to a real Windows app and keeps a single source of truth. Its one real uncertainty, JVM audio latency, can be settled in a two-day spike before any restructuring. If that spike fails even with the fallback, B is the next choice; structuring A's shared module carefully keeps B open later.

## Risks specific to this app

1. **Audio latency.** The engine mixes in roughly 5 ms buffers on AudioTrack. Java Sound on Windows goes through DirectSound and may add tens of milliseconds, which would make echoing the player's own notes feel laggy. Fallback: WASAPI through a native binding (JNA or the Java FFM API), behind the existing `NoteSynth` interface. Mitigation in the product: "echo played notes" can already be turned off for players using their keyboard's own sound.
2. **MIDI hot-plug.** The README promises unplug and replug detection. `javax.sound.midi` has no device-change callback, so the desktop implementation must poll the device list (every 1 to 2 seconds); whether the JVM reports new devices without a restart on Windows must be verified. Fallback: a native MIDI library (RtMidi binding or ktmidi).
3. **On-screen keyboard.** It is built on multi-touch; a mouse is a single pointer, so chords cannot be played with it. Proposed new scope: map computer-keyboard keys to notes (for example the A–L row to white keys, W E T Y U to black keys). Touchscreen laptops need testing for multi-touch delivery.
4. **Window behaviour.** Android-only behaviours need equivalents: landscape lock becomes a minimum window size and sensible aspect handling; immersive mode becomes optional fullscreen (F11); keep-screen-on needs a Windows call or is dropped; `allNotesOff` and `InputHub.clearHeld()` on pause move to window focus loss and minimise.
5. **Layouts at arbitrary sizes.** Screens were designed for 8 to 12 inch landscape tablets; resizable windows and large monitors need a pass.
6. **Distribution.** Unsigned installers trigger SmartScreen warnings. A code-signing certificate costs money and is a decision for the owner.

## Phased plan for alternative A

### Phase 0 — spike and version pinning (about 2 days, throwaway code)
- Minimal JVM `main` that drives the existing `SynthMixer` through `javax.sound.sampled.SourceDataLine`; measure key-to-sound latency at several buffer sizes.
- Read a USB MIDI keyboard with `javax.sound.midi`; test unplug and replug while running.
- Pin a Compose Multiplatform version, with matching multiplatform lifecycle and navigation artifacts, that is compatible with Kotlin 2.2.20 and AGP 8.13. Check the official compatibility table rather than assuming.
- Build check: confirm that a source set shared between `androidTarget` and `jvm` can use `java.*` APIs (`File`, `Thread`, `ConcurrentLinkedQueue`) cleanly. If it cannot, use the fallback structure: a plain Kotlin/JVM `:core` module (logic, synth, parsers, tests) consumed by both apps, with only the Compose UI in the multiplatform module.
- **Exit:** go or no-go on Java Sound, a decision on whether the native fallbacks are needed, and the module structure settled.

### Phase 1 — restructure with no behaviour change (about 3 to 4 days)
- New `:shared` multiplatform module with `androidTarget` and `jvm("desktop")`.
- Move `music/`, `content/`, engine logic, `engine/audio/*`, `engine/midi/*`, `ImportedSongStore`, and the UI into shared code, using the structure settled in phase 0 (strict `commonMain` without `java.*` only if B should stay open).
- Introduce small interfaces for what is Android-bound: `MidiInput` (start, stop, `status`), `KeyValueStore` (behind `ProgressStore` and `SettingsStore`), `SongFilePicker`; replace `Uri.encode` with a pure-Kotlin encoder.
- Swap `androidx.lifecycle` and `androidx.navigation` Compose artifacts for their multiplatform equivalents.
- `:app` shrinks to `MainActivity` plus the Android implementations. Tests move with the code.
- **Exit:** the Android APK behaves as before; CI on ubuntu is green.

### Phase 2 — Windows platform layer (about 4 to 5 days)
- `DesktopAudioEngine`: the same command queue and mixer thread as `AudioEngine`, writing to the output chosen in phase 0.
- `DesktopMidiInput`: opens every input device, feeds the existing `MidiParser`, publishes to `InputHub`, polls for hot-plug.
- File-backed `KeyValueStore` under `%APPDATA%\PianoTutor`; imported songs stored alongside.
- MIDI file import through a native file dialog.
- `:desktop` module with `main()`: window title and icon, minimum size, fullscreen toggle, focus-loss handling, clean shutdown of audio and MIDI.
- **Exit:** every lesson type, the drill, orientation, settings and MIDI import work on Windows with a real keyboard.

### Phase 3 — desktop usability (about 2 to 3 days)
- Computer-keyboard note input (new scope, see risk 3); mouse clicks on keys.
- Layout pass for resizable windows and high-DPI screens; Esc and back navigation.
- README section for Windows.

### Phase 4 — packaging and CI (about 2 days)
- `compose.desktop` native distribution producing an MSI or EXE with a bundled runtime.
- Add a `windows-latest` job to CI (desktop tests and package build); jpackage cannot cross-build from ubuntu.
- Extend the release workflow to attach the installer next to the APK.
- Optional: code signing, once the owner decides on a certificate.

## Open decisions
- Which alternative to pursue.
- Whether computer-keyboard note input is wanted in the first Windows release.
- Whether to pay for code signing, and whether Store distribution matters.
- Minimum supported Windows version (Windows 10 or Windows 11 only).
