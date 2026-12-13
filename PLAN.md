# Piano Tutor – plan

Native Android app (Kotlin, Jetpack Compose, minSdk 26, landscape) inspired by Skoove.
Goals: **hand placement, note recognition, playback**.

## Input / output
- **USB MIDI** through `android.media.midi` (class-compliant keyboards over USB-OTG; hot-plug detection, device picker).
- **On-screen keyboard** fallback so the app is usable with no instrument (touch -> same NoteOn/NoteOff events).
- Built-in polyphonic **synth** (AudioTrack, additive piano-ish tone) for demo playback and for echoing the player's notes.

## Optional views (each toggle in Settings / quick bar)
1. **Piano roll** – falling notes onto a keyboard, coloured by hand.
2. **Hand placement** – keyboard highlights + finger numbers (1-5), left/right colour, hand-position hint ("thumb on C").
3. **Score** – grand/treble/bass staff with moving cursor, note names optional.
4. **Status** – stage, phase, tempo, accuracy %, streak, stars, connected device.

## Mode 1 – Melody (note mode)
Per lesson, phases:
1. **Listen** – app plays the melody, visuals animate.
2. **Free play** – no tempo; wait-for-note, hints after mistakes; goes on only when the right note is played.
3. **Tempo ladder** – with metronome/count-in at 50% -> 70% -> 85% -> 100%; pass threshold on accuracy + timing windows; stars.
Hands: right, left, both (later stages).

## Mode 2 – Chords
Same loop (Listen -> Free play -> Tempo ladder) with chord targets: matching is set-based (all notes of the chord held, order free), shows the chord name, shape on the keyboard, and then progressions (e.g. I-IV-V-I) in rhythm.

## Stages (easy -> hard)
Melody: 1 three notes (C D E, RH) · 2 five-finger C position · 3 five-finger LH · 4 simple folk songs RH · 5 hands separate in new positions (G position) · 6 jumps/thumb crossing intro · 7 black keys (sharps/flats) · 8 both hands together · 9 longer pieces / key changes · 10 rhythm variety (dotted, rests, eighths).
Chords: 1 C major triad · 2 C/F/G · 3 minor triads (Am, Dm, Em) · 4 progressions I-IV-V · 5 inversions · 6 chords with black keys (D, A, Bb) · 7 seventh chords · 8 progressions with LH bass + RH chords.
Lessons unlock sequentially; stars saved locally.

## Extra didactic features
- **Note-reading drill** (flash cards on the staff, answer on keyboard).
- **Keyboard orientation** mini-lesson (finding C, black-key groups).
- **Metronome** & count-in, **loop/section practice**, speed control.
- **Hints**: wrong-note feedback, "you played X, expected Y", finger suggestion.
- Daily practice **streak**, progress per stage, mistakes heat-map per lesson.

## Architecture
Originally a single module `app`; now split into `core`, `ui`, `app` and `desktop` (see README). Package `com.pianotutor`:
`music/` (pure Kotlin model) · `content/` (stages) · `engine/` (MIDI, synth, clock, session state machines; unit-tested) · `ui/` (Compose components + screens) · `data/` (progress, settings in SharedPreferences).

## Build process
Scaffold + contracts first, then parallel agents per area on disjoint files, integrate, compile, unit tests, adversarial review.

## Target devices (decided)
8–12" Android tablets only: Lenovo Legion Tab Gen 5 (~8.8", 16:10) and OnePlus Pad 2 (~12.1", 7:5). Landscape-locked, no phone layouts.
- Layouts fill width with weights/`BoxWithConstraints` (no fixed dp sizes tied to one screen); keyboard range adapts (e.g. 3–5 octaves on 8", up to 5+ on 12").
- Touch targets >= 48dp; keys sized by available width. Tablet-sized typography.
- USB-C host MIDI via `android.media.midi`; USB-C is OTG-capable on both devices.
- Low-latency audio (AudioTrack PERFORMANCE_MODE_LOW_LATENCY).
- Note names: letters (C D E) or French solfege (Do Re Mi), user setting, applied everywhere via Notes.naming.
