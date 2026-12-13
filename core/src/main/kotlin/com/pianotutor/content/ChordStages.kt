package com.pianotutor.content

import com.pianotutor.content.Dsl.shape
import com.pianotutor.content.Dsl.steps
import com.pianotutor.music.ChordExercise
import com.pianotutor.music.ChordShape
import com.pianotutor.music.ChordStep
import com.pianotutor.music.Hand
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Stage

/**
 * Chord track. Matching is set based, so a bass note and the chord above it are separate consecutive steps
 * (LEFT-hand bass note first, then the RIGHT-hand chord); steps never overlap in time.
 * Chord names are written with letters (ChordShape.name) and rendered through Notes.chordName by the UI.
 */
internal object ChordStages {
    private const val POSTURE = "Sit tall with relaxed shoulders; keep your wrists level."
    private const val SHAPE = "Make a firm hand shape, then press all the notes at exactly the same moment."
    private const val RELEASE = "Release all the keys together on the beat, then rest your hand."
    private const val COUNT = "Count the beats out loud: 1 2 3 4."

    private val R = Hand.RIGHT
    private val L = Hand.LEFT

    // Root-position triads (right hand 1-3-5)
    private val C = shape("C", R, "C4 E4 G4", "1 3 5")
    private val F = shape("F", R, "F4 A4 C5", "1 3 5")
    private val G = shape("G", R, "G4 B4 D5", "1 3 5")
    private val Am = shape("Am", R, "A3 C4 E4", "1 3 5")
    private val Dm = shape("Dm", R, "D4 F4 A4", "1 3 5")
    private val Em = shape("Em", R, "E4 G4 B4", "1 3 5")
    private val D = shape("D", R, "D4 F#4 A4", "1 3 5")
    private val A = shape("A", R, "A3 C#4 E4", "1 3 5")
    private val Bb = shape("Bb", R, "Bb3 D4 F4", "1 3 5")
    private val Eb = shape("Eb", R, "Eb4 G4 Bb4", "1 3 5")
    private val CLeft = shape("C", L, "C3 E3 G3", "5 3 1")
    // Inversions and close voicings (stay near middle C)
    private val CoverE = shape("C/E", R, "E4 G4 C5", "1 2 5")
    private val CoverG = shape("C/G", R, "G4 C5 E5", "1 3 5")
    private val GoverB = shape("G/B", R, "B3 D4 G4", "1 2 5")
    private val FoverC = shape("F/C", R, "C4 F4 A4", "1 3 5")
    private val GClose = shape("G", R, "B3 D4 G4", "1 2 5")   // G triad, 1st inversion, stays near middle C
    private val FClose = shape("F", R, "A3 C4 F4", "1 2 5")    // F triad, 1st inversion, stays near middle C
    // Sevenths
    private val G7B = shape("G7/B", R, "B3 D4 F4 G4", "1 2 4 5")
    private val G7D = shape("G7/D", R, "D4 F4 G4 B4", "1 2 3 5")
    private val Cmaj7 = shape("Cmaj7", R, "C4 E4 G4 B4", "1 2 3 5")
    private val Am7 = shape("Am7", R, "A3 C4 E4 G4", "1 2 3 5")
    private val Dm7 = shape("Dm7", R, "D4 F4 A4 C5", "1 2 3 5")

    private fun bass(name: String, note: String) = shape(name, L, note, "5")

    private fun lesson(
        id: String, title: String, goal: String, tips: List<String>, hint: String, bpm: Int,
        steps: List<ChordStep>, beatsPerBar: Int = 4,
    ) = Lesson(
        id = id, kind = LessonKind.CHORD, title = title, goal = goal, tips = tips, handPositionHint = hint,
        chords = ChordExercise(id = id, title = title, bpm = bpm, beatsPerBar = beatsPerBar, steps = steps),
    )

    private fun stage(n: Int, title: String, description: String, vararg lessons: Lesson) =
        Stage(n, LessonKind.CHORD, title, description, lessons.toList())

    /** "Oom-pah" bar: bass on beats 1 and 3, chord on beats 2 and 4. */
    private fun Dsl.StepBuilder.oomPah(root: ChordShape, chord: ChordShape) {
        add(root, 1.0); add(chord, 1.0); add(root, 1.0); add(chord, 1.0)
    }
    private fun Dsl.StepBuilder.bassThenChord(root: ChordShape, chord: ChordShape, bassBeats: Double, chordBeats: Double) {
        add(root, bassBeats); add(chord, chordBeats)
    }

    val stages: List<Stage> = listOf(
        // 1 ------------------------------------------------------------------------------------
        stage(1, "Your First Chord", "Press three notes at once: the {chord:C} major triad, right hand 1-3-5.",
            lesson("c-01-01", "{chord:C} Major Chord",
                "Hold {C4}, {E4} and {G4} together, then let go.",
                listOf(POSTURE, "Thumb (1) on {C4}, middle finger (3) on {E4}, pinky (5) on {G4}.", SHAPE),
                "Right hand: 1 on {C4}, 3 on {E4}, 5 on {G4}", 50,
                steps { add(C, 8.0, 4.0); add(C, 8.0, 4.0) }),
            lesson("c-01-02", "Press and Release",
                "Play the chord on the beat and release it cleanly.",
                listOf(RELEASE, COUNT, "Keep the hand shape between chords: do not flatten your fingers."),
                "Right hand: 1 on {C4}, 3 on {E4}, 5 on {G4}", 56,
                steps { repeat(4) { add(C, 4.0, 2.0) } }),
            lesson("c-01-03", "Short and Long",
                "Mix short and long chords.",
                listOf("Count the length of each chord before you play it.", RELEASE, "Short chord = 1 beat, long chord = 3 beats."),
                "Right hand: 1 on {C4}, 3 on {E4}, 5 on {G4}", 60,
                steps { add(C, 4.0, 1.0); add(C, 4.0, 3.0); add(C, 4.0, 1.0); add(C, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-01-04", "{chord:C} Chord, Left Hand",
                "Play the same chord with your left hand: 5-3-1.",
                listOf("In the left hand the order reverses: pinky (5) on {C3}, thumb (1) on {G3}.", SHAPE, POSTURE),
                "Left hand: 5 on {C3}, 3 on {E3}, 1 on {G3}", 56,
                steps { repeat(4) { add(CLeft, 4.0, 3.0) } }),
        ),
        // 2 ------------------------------------------------------------------------------------
        stage(2, "{chord:C}, {chord:F} and {chord:G}", "Three major chords, one at a time.",
            lesson("c-02-01", "{chord:F} Major Chord",
                "Find {chord:F}: {F4}, {A4}, {C5}, and switch with {chord:C}.",
                listOf("Same 1-3-5 shape, a new place: thumb on {F4}.", "Move your whole arm, not just your fingers.", SHAPE),
                "Right hand: 1 on {F4}, 3 on {A4}, 5 on {C5}", 56,
                steps { add(F, 4.0, 3.0); add(C, 4.0, 3.0); add(F, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-02-02", "{chord:G} Major Chord",
                "Find {chord:G}: {G4}, {B4}, {D5}, and switch with {chord:C}.",
                listOf("Thumb on {G4}, the same hand shape.", "Look at the keyboard just once, then play by feel.", RELEASE),
                "Right hand: 1 on {G4}, 3 on {B4}, 5 on {D5}", 56,
                steps { add(G, 4.0, 3.0); add(C, 4.0, 3.0); add(G, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-02-03", "{chord:C}, {chord:F}, {chord:G}",
                "Play three chords in turn, with a pause to move.",
                listOf("Use the pause to prepare the next chord.", "Say the chord name aloud as you play it.", SHAPE),
                "Right hand: thumb (1) on the root of each chord", 60,
                steps { add(C, 4.0, 3.0); add(F, 4.0, 3.0); add(G, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-02-04", "Mix Them Up",
                "Play the three chords in a new order.",
                listOf("Look ahead to the next chord while you hold this one.", COUNT, RELEASE),
                "Right hand: thumb (1) on the root of each chord", 64,
                steps { add(G, 4.0, 3.0); add(C, 4.0, 3.0); add(F, 4.0, 3.0); add(C, 4.0, 3.0); add(G, 4.0, 3.0); add(F, 4.0, 3.0); add(C, 4.0, 3.0) }),
        ),
        // 3 ------------------------------------------------------------------------------------
        stage(3, "Minor Chords", "Minor chords sound sadder: {chord:Am}, {chord:Dm} and {chord:Em}.",
            lesson("c-03-01", "{chord:Am} Minor Chord",
                "Play {chord:Am}: {A3}, {C4}, {E4}.",
                listOf("The shape feels the same, but the middle note is lower: it is the minor third.", "Listen: does it sound happier or sadder than {chord:C}?", SHAPE),
                "Right hand: 1 on {A3}, 3 on {C4}, 5 on {E4}", 56,
                steps { add(Am, 4.0, 3.0); add(C, 4.0, 3.0); add(Am, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-03-02", "{chord:Dm} and {chord:Em}",
                "Play {chord:Dm} and {chord:Em} with the same shape.",
                listOf("{chord:Dm}: {D4}, {F4}, {A4}. {chord:Em}: {E4}, {G4}, {B4}.", "Slide the whole hand, keep the shape.", RELEASE),
                "Right hand: thumb (1) on {D4} for {chord:Dm}, on {E4} for {chord:Em}", 60,
                steps { add(Dm, 4.0, 3.0); add(Em, 4.0, 3.0); add(Dm, 4.0, 3.0); add(Em, 4.0, 3.0) }),
            lesson("c-03-03", "{chord:Am}, {chord:Dm}, {chord:Em}",
                "Play the three minor chords in turn.",
                listOf("Say the name of each chord before you play it.", "Keep fingers curved when you change.", COUNT),
                "Right hand: thumb (1) on the root of each chord", 60,
                steps { add(Am, 4.0, 3.0); add(Dm, 4.0, 3.0); add(Em, 4.0, 3.0); add(Am, 4.0, 3.0) }),
            lesson("c-03-04", "Happy and Sad",
                "Alternate between major and minor chords.",
                listOf("Listen for the happy (major) and sad (minor) colours.", "Keep a steady tempo through the changes.", SHAPE),
                "Right hand: thumb (1) on the root of each chord", 66,
                steps { add(C, 4.0, 3.0); add(Am, 4.0, 3.0); add(F, 4.0, 3.0); add(Dm, 4.0, 3.0); add(G, 4.0, 3.0); add(Em, 4.0, 3.0); add(C, 4.0, 3.0) }),
        ),
        // 4 ------------------------------------------------------------------------------------
        stage(4, "Chord Progressions", "The I-IV-V-I progression: {chord:C}, {chord:F}, {chord:G}, {chord:C}.",
            lesson("c-04-01", "I - IV - V - I, Slowly",
                "Play {chord:C}, {chord:F}, {chord:G}, {chord:C}, holding each for four beats.",
                listOf("This is the most common progression in music.", "Move early: arrive on the next chord on the beat.", SHAPE),
                "Right hand: 1 on {C4}, then {F4}, then {G4}, then {C4}", 56,
                steps { add(C, 4.0); add(F, 4.0); add(G, 4.0); add(C, 4.0) }),
            lesson("c-04-02", "Two Beats Each",
                "Play the progression with a quicker change.",
                listOf("Count 1-2 on each chord.", "Plan the move to the next chord during the last beat.", COUNT),
                "Right hand: thumb (1) on the root of each chord", 64,
                steps { repeat(2) { add(C, 2.0); add(F, 2.0); add(G, 2.0); add(C, 2.0) } }),
            lesson("c-04-03", "Release Between Chords",
                "Play I-IV-V-I with a short break between each chord.",
                listOf(RELEASE, "Use the break to move your hand.", "Keep the beat steady in your head."),
                "Right hand: thumb (1) on the root of each chord", 70,
                steps { repeat(2) { add(C, 4.0, 3.0); add(F, 4.0, 3.0); add(G, 4.0, 3.0); add(C, 4.0, 3.0) } }),
            lesson("c-04-04", "Longer Progression",
                "Play a longer progression with two beats per chord.",
                listOf("Think of the pattern: home, away, tension, home.", "The {chord:G} chord wants to go home to {chord:C}.", COUNT),
                "Right hand: thumb (1) on the root of each chord", 72,
                steps {
                    add(C, 2.0); add(F, 2.0); add(C, 2.0); add(G, 2.0)
                    add(C, 2.0); add(F, 2.0); add(G, 4.0, 3.0)
                    add(C, 4.0)
                }),
        ),
        // 5 ------------------------------------------------------------------------------------
        stage(5, "Inversions", "Turn chords upside down to move less and sound smoother.",
            lesson("c-05-01", "{chord:C}: Root, First, Second",
                "Play {chord:C} in three positions: {C4}-{E4}-{G4}, {E4}-{G4}-{C5} and {G4}-{C5}-{E5}.",
                listOf("The same three notes, different lowest note.", "Fingering: root 1-3-5, first inversion 1-2-5, second inversion 1-3-5.", SHAPE),
                "Right hand: root position 1-3-5; first inversion 1-2-5; second inversion 1-3-5", 56,
                steps { add(C, 4.0, 3.0); add(CoverE, 4.0, 3.0); add(CoverG, 4.0, 3.0); add(CoverE, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-05-02", "Close Position: {chord:F} and {chord:G}",
                "Play {chord:C}, {chord:F} and {chord:G} without moving your hand much.",
                listOf("Use inversions to keep your hand near middle {C}.", "{chord:G} is {B3}-{D4}-{G4}; {chord:F} is {A3}-{C4}-{F4}.", "Move the fewest fingers possible."),
                "Right hand stays near {C4}: {chord:C} 1-3-5, {chord:G} 1-2-5, {chord:F} 1-2-5", 60,
                steps { repeat(2) { add(C, 4.0, 3.0); add(FClose, 4.0, 3.0); add(C, 4.0, 3.0); add(GClose, 4.0, 3.0) } }),
            lesson("c-05-03", "Smooth I-IV-V-I",
                "Play {chord:C}, {chord:F/C}, {chord:G/B}, {chord:C} with tiny hand moves.",
                listOf("Slash chords: the note after the slash is the lowest note.", "Fingers stay close: each change moves your hand only a step or two.", COUNT),
                "Right hand stays near {C4}", 64,
                steps { repeat(2) { add(C, 4.0, 3.0); add(FoverC, 4.0, 3.0); add(GoverB, 4.0, 3.0); add(C, 4.0, 3.0) } }),
            lesson("c-05-04", "Smooth Voice Leading",
                "Play {chord:C} - {chord:G/B} - {chord:Am} - {chord:F/C} smoothly.",
                listOf("Most fingers move only a step or a third from one chord to the next, so the hand stays calm.", "Keep thumb, 2nd and 5th fingers close to the keys.", "Listen for the smooth line in the top note and the bass note."),
                "Right hand stays around {C4}", 72,
                steps { repeat(2) { add(C, 4.0, 3.0); add(GoverB, 4.0, 3.0); add(Am, 4.0, 3.0); add(FoverC, 4.0, 3.0) }; add(C, 4.0) }),
        ),
        // 6 ------------------------------------------------------------------------------------
        stage(6, "Chords with Black Keys", "{chord:D}, {chord:A}, {chord:Bb} and {chord:Eb} use black keys.",
            lesson("c-06-01", "{chord:D} and {chord:A}",
                "Find the black key in each chord: {F#4} in {chord:D} and {C#4} in {chord:A}.",
                listOf("Your middle finger (3) plays the black key.", "Shape stays the same: 1-3-5.", "Reach the black key with the fingertip, slightly forward."),
                "Right hand: {chord:D}: 1 on {D4}, 3 on {F#4}, 5 on {A4}; {chord:A}: 1 on {A3}, 3 on {C#4}, 5 on {E4}", 56,
                steps { add(D, 4.0, 3.0); add(A, 4.0, 3.0); add(D, 4.0, 3.0); add(A, 4.0, 3.0) }),
            lesson("c-06-02", "{chord:Bb} and {chord:Eb}",
                "Find the flat chords: {chord:Bb} and {chord:Eb}.",
                listOf("{chord:Bb} is {Bb3}-{D4}-{F4}: the thumb plays a black key.", "{chord:Eb} is {Eb4}-{G4}-{Bb4}.", SHAPE),
                "Right hand: {chord:Bb}: 1 on {Bb3}; {chord:Eb}: 1 on {Eb4}", 56,
                steps { add(Bb, 4.0, 3.0); add(Eb, 4.0, 3.0); add(Bb, 4.0, 3.0); add(Eb, 4.0, 3.0) }),
            lesson("c-06-03", "Black-Key Mix",
                "Combine {chord:D}, {chord:A}, {chord:Bb} and {chord:Eb} with {chord:C}.",
                listOf("Say each chord name before you move.", "Use the break to plan the next shape.", COUNT),
                "Right hand: thumb (1) on the root of each chord", 60,
                steps { add(C, 4.0, 3.0); add(Bb, 4.0, 3.0); add(Eb, 4.0, 3.0); add(Bb, 4.0, 3.0); add(A, 4.0, 3.0); add(D, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-06-04", "Progression in {D}",
                "Play {chord:D}, {chord:G}, {chord:A}, {chord:D}.",
                listOf("The I-IV-V-I pattern, in a new key.", "{chord:G} is close to {chord:D}: use the small shape {B3}-{D4}-{G4}.", RELEASE),
                "Right hand: {chord:D}: 1-3-5 from {D4}; {chord:G} 1-2-5 from {B3}; {chord:A} 1-3-5 from {A3}", 64,
                steps { repeat(2) { add(D, 4.0, 3.0); add(GClose, 4.0, 3.0); add(A, 4.0, 3.0); add(D, 4.0, 3.0) } }),
        ),
        // 7 ------------------------------------------------------------------------------------
        stage(7, "Seventh Chords", "Four-note chords with a richer sound.",
            lesson("c-07-01", "{chord:G7} Resolves to {chord:C}",
                "Play {chord:G7} ({B3}-{D4}-{F4}-{G4}) and let it resolve to {chord:C}.",
                listOf("{chord:G7} has four notes: use fingers 1-2-4-5.", "The {chord:G7} chord wants to go home to {chord:C}.", SHAPE),
                "Right hand: {chord:G7}: 1 on {B3}, 2 on {D4}, 4 on {F4}, 5 on {G4}", 56,
                steps { add(G7B, 4.0, 3.0); add(C, 4.0, 3.0); add(G7B, 4.0, 3.0); add(C, 4.0, 3.0) }),
            lesson("c-07-02", "{chord:Cmaj7} and {chord:Am7}",
                "Play the dreamy {chord:Cmaj7} and {chord:Am7}.",
                listOf("{chord:Cmaj7}: {C4}-{E4}-{G4}-{B4}, fingers 1-2-3-5.", "{chord:Am7}: {A3}-{C4}-{E4}-{G4}, fingers 1-2-3-5.", "Keep the hand rounded; do not squeeze."),
                "Right hand: 1-2-3-5 on four neighbouring white keys", 56,
                steps { add(Cmaj7, 4.0, 3.0); add(Am7, 4.0, 3.0); add(Cmaj7, 4.0, 3.0); add(Am7, 4.0, 3.0) }),
            lesson("c-07-03", "ii - V - I",
                "Play {chord:Dm7}, {chord:G7/D}, {chord:Cmaj7} with very small moves.",
                listOf("Only two fingers change between chords.", "Listen to how the chords fit together.", COUNT),
                "Right hand stays near {C4}: fingers 1-2-3-5", 66,
                steps { repeat(2) { add(Dm7, 4.0, 3.0); add(G7D, 4.0, 3.0); add(Cmaj7, 4.0, 3.0) } }),
            lesson("c-07-04", "Seventh Chord Loop",
                "Play {chord:Cmaj7}, {chord:Am7}, {chord:Dm7}, {chord:G7/D} in a loop.",
                listOf("Very common in jazz and pop.", "Plan each move one beat ahead.", RELEASE),
                "Right hand: fingers 1-2-3-5 for each seventh chord", 72,
                steps { repeat(2) { add(Cmaj7, 4.0, 3.0); add(Am7, 4.0, 3.0); add(Dm7, 4.0, 3.0); add(G7D, 4.0, 3.0) }; add(Cmaj7, 4.0) }),
        ),
        // 8 ------------------------------------------------------------------------------------
        stage(8, "Bass and Chords", "Left-hand bass notes with right-hand chords, like a real accompaniment.",
            lesson("c-08-01", "Bass, Then Chord",
                "Play a left-hand bass note, then the right-hand chord on the next beat.",
                listOf("Left pinky (5) plays the bass note, right hand plays the chord.", "Bass on beat 1, chord on beat 2, silence on beats 3 and 4.", COUNT),
                "Left pinky (5) on the bass note; right hand 1-3-5 on the chord", 60,
                steps {
                    for ((root, chord) in listOf(bass("C", "C3") to C, bass("F", "F2") to FClose, bass("G", "G2") to GClose, bass("C", "C3") to C)) {
                        add(root, 1.0); add(chord, 3.0, 2.0)
                    }
                    for ((root, chord) in listOf(bass("C", "C3") to C, bass("G", "G2") to GClose, bass("C", "C3") to C)) {
                        add(root, 1.0); add(chord, 3.0, 2.0)
                    }
                }),
            lesson("c-08-02", "I - V - vi - IV",
                "Play the famous pop loop {chord:C}, {chord:G}, {chord:Am}, {chord:F} with bass and chord.",
                listOf("Hundreds of songs use this progression.", "The right hand stays in one small area, so each chord change is only a short shift.", "Bass note: pinky of the left hand."),
                "Left pinky (5) on the bass note; right hand around {C4}", 76,
                steps {
                    val loop = listOf(bass("C", "C3") to C, bass("G", "G2") to GClose, bass("Am", "A2") to Am, bass("F", "F2") to FClose)
                    repeat(2) { for ((root, chord) in loop) bassThenChord(root, chord, 1.0, 3.0) }
                    add(bass("C", "C3"), 1.0); add(C, 3.0)
                }),
            lesson("c-08-03", "Oom-Pah Blues",
                "Play a 12-bar blues feel: bass and chord alternating on every beat.",
                listOf("Bass-chord-bass-chord: like a heartbeat.", "The blues has 12 bars: {chord:C} four bars, {chord:F} two, {chord:C} two, {chord:G}, {chord:F}, {chord:C}, {chord:G}.", "Keep the beat bouncing, but relaxed."),
                "Left pinky (5) on the bass note; right hand around {C4}", 84,
                steps {
                    val c = bass("C", "C3") to C
                    val f = bass("F", "F2") to FClose
                    val g = bass("G", "G2") to GClose
                    for ((root, chord) in listOf(c, c, c, c, f, f, c, c, g, f, c, g)) oomPah(root, chord)
                }),
            lesson("c-08-04", "Ballad Pattern",
                "Play a slow ballad: a long bass note followed by a chord, vi-IV-I-V.",
                listOf("Two beats of bass, two beats of chord.", "Let the bass ring: lift only at the last moment.", "Feel the flow: the chord and the next bass note are connected."),
                "Left pinky (5) on the bass note; right hand around {C4}", 66,
                steps {
                    val loop = listOf(bass("Am", "A2") to Am, bass("F", "F2") to FClose, bass("C", "C3") to C, bass("G", "G2") to GClose)
                    repeat(2) { for ((root, chord) in loop) bassThenChord(root, chord, 2.0, 2.0) }
                    add(bass("Am", "A2"), 2.0); add(Am, 2.0)
                    add(bass("C", "C3"), 2.0); add(C, 2.0)
                }),
        ),
    )
}
