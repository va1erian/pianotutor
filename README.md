# Piano Tutor

A piano learning app (Kotlin, Compose Material3), inspired by Skoove, for 8-12 inch Android tablets (for example Lenovo Legion Tab Gen 5 and OnePlus Pad 2) and for Windows. On Android it is landscape-locked and not designed for phones. It teaches hand placement, note recognition and playback.

## Features
- Optional views, each toggled in Settings: piano roll (falling notes), hand placement (coloured keys and finger numbers 1-5), score (staff), status panel.
- Input from a USB MIDI keyboard (`android.media.midi`, hot-plug supported) or the on-screen multi-touch keyboard.
- Built-in low-latency polyphonic piano-like synth and metronome click.
- Melody lessons and chord lessons. Each runs Listen, then Free play (waits for the right note, with hints), then a tempo ladder at 50, 70, 85 and 100 percent with count-in and metronome. Chord matching is set based: all chord notes held, in any order.
- Note-reading drill, keyboard orientation mini-lesson, stars, daily streak.
- Note names are selectable in Settings: letters (C D E) or French solfege (Do Re Mi). The choice applies everywhere, including lesson text and coaching messages.

## Build and run
Requirements: JDK 17+ and the Android SDK (set `sdk.dir` in `local.properties`).

    ./gradlew :core:test :app:assembleDebug

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it with `adb install -r app/build/outputs/apk/debug/app-debug.apk`.

## Windows app
Requirements: JDK 17 or newer. Built with Compose Multiplatform for desktop; the installer bundles its own Java runtime.

    ./gradlew :desktop:run                        # run from source
    ./gradlew :desktop:createReleaseDistributable # shrunk app folder in desktop/build/compose/binaries/main-release/app
    ./gradlew :desktop:packageReleaseSetupExe     # single-file installer (needs Inno Setup), about 34 MB
    ./gradlew :desktop:packageReleaseMsi          # MSI alternative, larger

- Input: a USB MIDI keyboard (the device list is re-read every 1.5 s to follow plugging and unplugging), the mouse on the on-screen keys, or the computer keyboard: `A S D F G H J K L ;` are the white keys from C, `W E T Y U O P` the black keys, `Z` and `X` shift the octave.
- `F11` toggles fullscreen. Sound stops and held keys are released when the window loses focus.
- Progress, settings and imported songs are stored in `%APPDATA%\PianoTutor`.
- Size: the release build is shrunk with ProGuard and packed with LZMA. `-PcompressRuntime` additionally compresses the bundled Java runtime, which makes the installed folder about 30 MB smaller but the installer larger.

## Connecting a USB MIDI keyboard
1. Use a class-compliant USB MIDI keyboard and a USB-C OTG adapter or cable.
2. Plug it into the tablet, then open the app. The status panel and Settings show the connected device.
3. Play. Note on and off are read. Sustain pedal is ignored. Unplugging and replugging is detected. Without a keyboard, use the on-screen keys.

## Curriculum
- Melody stages: three notes, five-finger position, left hand, folk songs, new hand positions, thumb crossing, black keys, both hands, longer pieces, rhythm variety, and public-domain game-music roots (Korobeiniki, Rondo alla Turca, Fur Elise, Hall of the Mountain King).
- Chord stages: C major triad, C/F/G, minor triads, I-IV-V progressions, inversions, chords with black keys, seventh chords, progressions with left-hand bass.
- Lessons unlock in sequence; progress and stars are stored locally.

## Project structure
Package `com.pianotutor`, in four Gradle modules: `core` (plain Kotlin/JVM logic and all unit tests), `ui` (Compose Multiplatform screens shared by both apps), `app` (Android shell: activity, AudioTrack, `android.media.midi`, SharedPreferences) and `desktop` (Windows shell: window, Java Sound audio and MIDI, files under `%APPDATA%\PianoTutor`, packaging).
- `music/` pure model (notes, lessons, `Notes` naming)
- `content/` curriculum and orientation steps
- `engine/` practice sessions, scoring, note drill, audio synth, MIDI input
- `data/` progress and settings stores (over a small key-value interface)
- `ui/components/` keyboard, piano roll, score, status, theme
- `ui/screens/` home, lesson, drill, orientation, settings
- unit tests in `core/src/test/kotlin`

See `PLAN.md` for the design plan.

## Continuous integration and releases

- `.github/workflows/ci.yml` runs the unit tests and a debug build on every push to `main` and on pull requests.
- `.github/workflows/release.yml` builds a release APK and attaches it to the GitHub release when you push a tag such as `v1.0.0`:

  ```
  git tag v1.0.0
  git push origin v1.0.0
  ```

  It can also be started manually from the Actions tab (workflow dispatch) with a tag name.
  The release is created automatically if it does not exist yet; the APK is named `pianotutor-<version>.apk`.
  The version name comes from the tag and the version code from the workflow run number.
- **Signing:** with no secrets configured the APK is signed with the debug key (installable, but not for the Play Store).
  To sign with your own key, add these repository secrets: `ANDROID_KEYSTORE_BASE64` (`base64 -w0 release.jks`),
  `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- **Timing strictness** (Settings) now changes the on-time window used in the tempo phase: Easy ±0.5 beat, Normal ±0.35, Strict ±0.2.

## Sound mute and "My songs"

- **Mute:** the "Sound / Muted" button (lesson, note drill and keyboard tour screens, and a switch in Settings) silences all app sound -
  demo playback, metronome and the echo of your own keys - so you can hear only a real keyboard with its own speakers. The setting is remembered.
- **My songs (MIDI import):** import a standard MIDI file (`.mid`) from the device and it becomes a lesson that works with
  Listen / Free play / Tempo ladder, the piano roll and the score. Choose which tracks to use and "Melody only" (right hand, highest
  note of each chord) or "Both hands" (split at middle C). Long files are trimmed to the first bars and the tempo is clamped.
  Files stay on the device. Only import MIDI files you have the right to use; the app ships only public-domain music
  (folk songs and classical works), not commercial game soundtracks.
