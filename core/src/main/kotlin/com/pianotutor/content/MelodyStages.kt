package com.pianotutor.content

import com.pianotutor.content.Dsl.left
import com.pianotutor.content.Dsl.mix
import com.pianotutor.content.Dsl.right
import com.pianotutor.music.Lesson
import com.pianotutor.music.LessonKind
import com.pianotutor.music.Melody
import com.pianotutor.music.NoteEvent
import com.pianotutor.music.Stage

/**
 * Melody track. All texts use LessonText tokens ({C4}, {C}, {chord:Am}) so they follow the note-naming setting.
 * Only traditional / public-domain tunes and original exercises are used.
 */
internal object MelodyStages {
    private const val POSTURE = "Sit tall with relaxed shoulders, forearms level with the keys."
    private const val CURVE = "Curve your fingers as if holding a small ball and play with the fingertips."
    private const val WRIST = "Keep your wrist loose: no sagging, no lifting."
    private const val COUNT = "Count the beats out loud: 1 2 3 4."

    private fun lesson(
        id: String, title: String, goal: String, tips: List<String>, hint: String, bpm: Int,
        notes: List<NoteEvent>, key: String = "{C} major", beatsPerBar: Int = 4,
    ) = Lesson(
        id = id, kind = LessonKind.MELODY, title = title, goal = goal, tips = tips, handPositionHint = hint,
        melody = Melody(id = id, title = title, bpm = bpm, beatsPerBar = beatsPerBar, notes = notes, keyName = key),
    )

    private fun stage(n: Int, title: String, description: String, vararg lessons: Lesson) =
        Stage(n, LessonKind.MELODY, title, description, lessons.toList())

    // Reused tunes -------------------------------------------------------------------------------
    private const val MARY_C = "E4 D4 C4 D4 | E4 E4 E4:2 | D4 D4 D4:2 | E4 G4 G4:2 | E4 D4 C4 D4 | E4 E4 E4 E4 | D4 D4 E4 D4 | C4:4"
    private const val MARY_LH = "E3 D3 C3 D3 | E3 E3 E3:2 | D3 D3 D3:2 | E3 G3 G3:2 | E3 D3 C3 D3 | E3 E3 E3 E3 | D3 D3 E3 D3 | C3:4"
    private const val ODE_C = "E4 E4 F4 G4 | G4 F4 E4 D4 | C4 C4 D4 E4 | E4:1.5 D4:0.5 D4:2 | " +
        "E4 E4 F4 G4 | G4 F4 E4 D4 | C4 C4 D4 E4 | D4:1.5 C4:0.5 C4:2"

    val stages: List<Stage> = listOf(
        // 1 ------------------------------------------------------------------------------------
        stage(1, "Three Notes", "Meet {C4}, {D4} and {E4} with your right hand: fingers 1, 2 and 3.",
            lesson("m-01-01", "Your First Three Notes",
                "Play {C4}, {D4} and {E4} with fingers 1, 2 and 3 of your right hand.",
                listOf(POSTURE, CURVE, "Put your right thumb on middle {C} ({C4}); fingers 2 and 3 rest on the next two white keys."),
                "Right thumb (1) on {C4}, finger 2 on {D4}, finger 3 on {E4}", 50,
                right("C4 D4 E4 D4 | C4 D4 E4:2", "C4")),
            lesson("m-01-02", "Up and Down",
                "Walk up and down the three notes smoothly, one finger per key.",
                listOf(WRIST, "Use one finger for each key: thumb on {C4}, 2 on {D4}, 3 on {E4}.", "Press, then release: let the key come back up."),
                "Right thumb (1) on {C4}; your hand does not move", 55,
                right("C4 D4 E4 E4 | D4 C4 C4:2 | E4 D4 C4 D4 | E4:2 C4:2", "C4")),
            lesson("m-01-03", "Repeat and Step",
                "Play repeated notes and steps, and hold long notes for two or four beats.",
                listOf("Repeated notes: lift the finger fully, then play again.", COUNT, "Hold long notes while you count, then release together with the beat."),
                "Right thumb (1) on {C4}", 60,
                right("E4 E4 D4 D4 | C4 C4 D4:2 | E4 E4 D4 D4 | C4:4", "C4")),
            lesson("m-01-04", "Mary Had a Little Lamb (3 notes)",
                "Play the start of a well-known tune with only three notes.",
                listOf("Hum the tune first, then play it.", CURVE, "The tune moves by steps or repeats a note: {E4} {D4} {C4}."),
                "Right thumb (1) on {C4}", 60,
                right("E4 D4 C4 D4 | E4 E4 E4:2 | D4 D4 D4:2 | E4 E4 E4:2", "C4")),
        ),
        // 2 ------------------------------------------------------------------------------------
        stage(2, "Five-Finger {C} Position", "Rest all five fingers of your right hand on {C4} to {G4}.",
            lesson("m-02-01", "Five-Finger Scale",
                "Play {C4} to {G4} and back, one finger per key (1-2-3-4-5).",
                listOf("Rest all five fingers on the keys before you start.", "Thumb 1 on {C4}, pinky 5 on {G4}.", WRIST),
                "Right hand: thumb (1) on {C4}, fingers 2-3-4 on {D4} {E4} {F4}, pinky (5) on {G4}", 60,
                right("C4 D4 E4 F4 | G4 F4 E4 D4 | C4:4", "C4")),
            lesson("m-02-02", "Finger Patterns",
                "Play skips and patterns with a steady hand.",
                listOf("Keep the hand quiet and let the fingers do the work.", "Say the finger numbers aloud as you play.", CURVE),
                "Right hand in five-finger position: thumb (1) on {C4}", 60,
                right("C4 E4 D4 F4 | E4 G4 F4 E4 | D4 C4 D4 E4 | C4:4", "C4")),
            lesson("m-02-03", "Mary Had a Little Lamb",
                "Play a complete familiar tune with the right hand.",
                listOf("Sing the words in your head while you play.", "The tune reaches {G4} with your pinky (5).", COUNT),
                "Right hand: thumb (1) on {C4}", 72, right(MARY_C, "C4")),
            lesson("m-02-04", "Lightly Row (first half)",
                "Jump between neighbouring fingers while keeping the beat.",
                listOf("Start on {G4} with your pinky (5).", "Look ahead: read the next note while you play this one.", WRIST),
                "Right hand: thumb (1) on {C4}", 70,
                right("G4 E4 E4:2 | F4 D4 D4:2 | C4 D4 E4 F4 | G4 G4 G4:2", "C4")),
        ),
        // 3 ------------------------------------------------------------------------------------
        stage(3, "Left-Hand {C} Position", "Now the left hand: pinky (5) on {C3}, thumb (1) on {G3}.",
            lesson("m-03-01", "Left-Hand Five-Finger Scale",
                "Play {C3} to {G3} and back with your left hand, fingers 5-4-3-2-1.",
                listOf("The left pinky (5) is the lowest finger: put it on {C3}.", "Your left thumb (1) lands on {G3}.", POSTURE),
                "Left hand: pinky (5) on {C3}, thumb (1) on {G3}", 60,
                left("C3 D3 E3 F3 | G3 F3 E3 D3 | C3:4", "C3")),
            lesson("m-03-02", "Left-Hand Patterns",
                "Play skips and patterns with a relaxed left hand.",
                listOf("The numbers go DOWN as you go UP: 5-4-3-2-1.", CURVE, "Keep the left wrist at the same height as the right."),
                "Left hand: pinky (5) on {C3}", 60,
                left("C3 E3 D3 F3 | E3 G3 F3 E3 | D3 C3 D3 E3 | C3:4", "C3")),
            lesson("m-03-03", "Mary in the Bass",
                "Play a familiar tune with your left hand, one octave lower.",
                listOf("It is the same tune, but lower and with the other hand.", "Hum it first, then play it.", COUNT),
                "Left hand: pinky (5) on {C3}", 66, left(MARY_LH, "C3")),
            lesson("m-03-04", "Call and Answer",
                "Play a phrase with your right hand, then answer with your left.",
                listOf("Right hand first, then the left hand repeats one octave lower.", "Rest the hand that is waiting.", COUNT),
                "Right thumb (1) on {C4}, left pinky (5) on {C3}", 60,
                mix(right("C4 D4 E4 F4 | G4:2 E4:2", "C4"), left("C3 D3 E3 F3 | G3:2 E3:2", "C3", start = 8.0))),
        ),
        // 4 ------------------------------------------------------------------------------------
        stage(4, "Long Notes, Rests and Leaps", "Half notes, whole notes, rests and bigger jumps.",
            lesson("m-04-01", "Half and Whole Notes",
                "Hold half notes for 2 beats and whole notes for 4 beats.",
                listOf("Keep the key down for the whole length of the note.", "Count: 1-2 for a half note, 1-2-3-4 for a whole note.", "Release exactly on the next beat."),
                "Right thumb (1) on {C4}", 60,
                right("C4:2 D4:2 | E4:4 | G4:2 E4:2 | C4:4", "C4")),
            lesson("m-04-02", "Rests",
                "Stay silent for a rest: count it, lift your hand, and come back in time.",
                listOf("Rest = a silent beat: keep counting.", "Lift your hand gently during the rest.", "Do not rush the note after the rest."),
                "Right thumb (1) on {C4}", 60,
                right("C4 D4 E4 r | C4 D4 E4 r | E4 F4 G4 r | G4 F4 E4 r | E4 D4 C4:2", "C4")),
            lesson("m-04-03", "Skips and Leaps",
                "Jump a third or a fifth without looking down.",
                listOf("Let the finger find the key by feel: feel the black key groups.", "Think of the finger number before you jump.", "Keep your arm relaxed for a leap."),
                "Right thumb (1) on {C4}, pinky (5) on {G4}", 64,
                right("C4 E4 G4 E4 | D4 F4 E4 C4 | G4 E4 C4 E4 | D4 G4 C4:2", "C4")),
            lesson("m-04-04", "Lightly Row",
                "Play a whole song in one flowing line.",
                listOf("Think in phrases of four beats, not note by note.", "The second half repeats the first, with a new ending.", "Take a breath at the end of each phrase."),
                "Right thumb (1) on {C4}", 80,
                right("G4 E4 E4:2 | F4 D4 D4:2 | C4 D4 E4 F4 | G4 G4 G4:2 | " +
                    "G4 E4 E4:2 | F4 D4 D4:2 | C4 E4 G4 G4 | C4:4", "C4")),
        ),
        // 5 ------------------------------------------------------------------------------------
        stage(5, "Rhythm and First Tunes", "Dotted rhythms, eighth notes and your first complete tunes with them.",
            lesson("m-05-01", "Dotted Rhythm",
                "Play long-short (dotted) rhythms precisely.",
                listOf("Dotted quarter = 3 half-beats; the short note is 1 half-beat.", "Say \"long-short, long-short\" as you play.", COUNT),
                "Right thumb (1) on {C4}", 60,
                right("C4:1.5 D4:0.5 E4:1.5 F4:0.5 | G4:2 E4:2 | F4:1.5 E4:0.5 D4:1.5 C4:0.5 | D4:2 C4:2", "C4")),
            lesson("m-05-02", "Eighth-Note Runs",
                "Play two notes to every beat in a smooth, even flow.",
                listOf("Say \"1-and-2-and-3-and-4-and\".", "Keep the fingers close to the keys for speed.", "Relax: tension slows you down."),
                "Right thumb (1) on {C4}", 60,
                right("C4:0.5 D4:0.5 E4:0.5 F4:0.5 G4:0.5 F4:0.5 E4:0.5 D4:0.5 | " +
                    "E4:0.5 F4:0.5 G4:0.5 F4:0.5 E4:0.5 D4:0.5 C4:1 | " +
                    "G4:0.5 E4:0.5 C4:0.5 E4:0.5 G4:0.5 E4:0.5 C4:1 | C4:4", "C4")),
            lesson("m-05-03", "Hot Cross Buns",
                "Play a traditional tune with a mix of long and short notes.",
                listOf("Two quick notes make one beat: say \"one-and\".", "Sing it as you play.", WRIST),
                "Right thumb (1) on {C4}", 70,
                right("E4 D4 C4:2 | E4 D4 C4:2 | C4:0.5 C4:0.5 C4:0.5 C4:0.5 D4:0.5 D4:0.5 D4:0.5 D4:0.5 | E4 D4 C4:2", "C4")),
            lesson("m-05-04", "Twinkle, Twinkle, Little Star",
                "Play the complete tune: six phrases with a reaching hand.",
                listOf("In phrase 1 shift your hand up one key for {G4} and {A4} (fingers 4 and 5), then slide back so the thumb returns to {C4}.", "Notice the form: phrase 1, phrase 2, then phrase 3 twice, then 1 and 2 again.", "Play it softly, then loudly."),
                "Right thumb (1) on {C4}; for {G4} {A4} the hand shifts up one key (fingers 4-5), then returns", 80, run {
                    val p1 = "C4/1 C4/1 G4/4 G4/4 A4/5 A4/5 G4/4:2 | "
                    val p2 = "F4/4 F4/4 E4/3 E4/3 D4/2 D4/2 C4/1:2 | "
                    val p3 = "G4/5 G4/5 F4/4 F4/4 E4/3 E4/3 D4/2:2 | "
                    right(p1 + p2 + p3 + p3 + p1 + p2)
                }),
        ),
        // 6 ------------------------------------------------------------------------------------
        stage(6, "Folk Songs", "Play well-known traditional tunes, including a round for both hands.",
            lesson("m-06-01", "Au Clair de la Lune",
                "Play a French children's song.",
                listOf("Three {C4}s then a step up to {D4}.", "Hold the half notes for two full beats.", CURVE),
                "Right thumb (1) on {C4}", 70,
                right("C4 C4 C4 D4 | E4:2 D4:2 | C4 E4 D4 D4 | C4:4", "C4")),
            lesson("m-06-02", "Jingle Bells (chorus)",
                "Play the chorus, with its repeated notes and a jump to {G4}.",
                listOf("Lift the finger between repeated notes.", "After {G4}, bring your thumb back to {C4}.", "Short-short-long: count it carefully."),
                "Right thumb (1) on {C4}, pinky (5) on {G4}", 80,
                right("E4 E4 E4:2 | E4 E4 E4:2 | E4 G4 C4:1.5 D4:0.5 | E4:4 | F4 F4 F4:1.5 F4:0.5 | " +
                    "F4 E4 E4 E4:0.5 E4:0.5 | E4 D4 D4 E4 | D4:2 G4:2", "C4")),
            lesson("m-06-03", "Ode to Joy",
                "Play the famous theme, including dotted notes.",
                listOf("Dotted note lasts one and a half beats; the next note is short.", "Play both halves with the same smooth touch.", "Look for the pattern: the second half is nearly the same as the first."),
                "Right thumb (1) on {C4}", 76, right(ODE_C, "C4")),
            lesson("m-06-04", "Frère Jacques",
                "Play a French round with eighth notes and a left-hand ending.",
                listOf("The tune is built from short phrases that repeat.", "Play the final low {G3} with your left thumb (1).", "In the third line, stretch fingers 4 and 5 for {G4} and {A4}."),
                "Right thumb (1) on {C4}, left thumb (1) on {G3} for the ending", 72,
                mix(right("C4/1 D4/2 E4/3 C4/1 | C4/1 D4/2 E4/3 C4/1 | E4/3 F4/4 G4/5:2 | E4/3 F4/4 G4/5:2 | " +
                    "G4/4:0.5 A4/5:0.5 G4/4:0.5 F4/3:0.5 E4/2 C4/1 | G4/4:0.5 A4/5:0.5 G4/4:0.5 F4/3:0.5 E4/2 C4/1", start = 0.0),
                    right("C4/1 r:1 C4/1:2 | C4/1 r:1 C4/1:2", start = 24.0),
                    left("r:1 G3/1 r:2 | r:1 G3/1 r:2", start = 24.0))),
        ),
        // 7 ------------------------------------------------------------------------------------
        stage(7, "New Position: {G}", "Move your right hand to a new home: thumb on {G4}.",
            lesson("m-07-01", "{G} Position",
                "Play {G4} up to {D5} and back with fingers 1 to 5.",
                listOf("Lift your whole hand and place the thumb on {G4}.", "Fingers 2-3-4-5 cover {A4} {B4} {C5} {D5}.", POSTURE),
                "Right thumb (1) on {G4}, pinky (5) on {D5}", 60,
                right("G4 A4 B4 C5 | D5 C5 B4 A4 | G4:4", "G4"), key = "{G} major"),
            lesson("m-07-02", "Mary in {G}",
                "Play a tune you know in a new place on the keyboard.",
                listOf("It is the same tune, just higher: start with finger 3.", "Check the position again before you play.", COUNT),
                "Right thumb (1) on {G4}", 72,
                right("B4 A4 G4 A4 | B4 B4 B4:2 | A4 A4 A4:2 | B4 D5 D5:2 | B4 A4 G4 A4 | B4 B4 B4 B4 | A4 A4 B4 A4 | G4:4", "G4"),
                key = "{G} major"),
            lesson("m-07-03", "Meet {F#}",
                "Find the black key {F#4} and play it with finger 3.",
                listOf("Black keys are higher and further back: play them closer to the tip of the finger.", "Thumb on {D4}; {F#4} is the black key under finger 3.", "In this position the notes are {D4} {E4} {F#4} {G4} {A4}."),
                "Right thumb (1) on {D4}, finger 3 on the black key {F#4}", 60,
                right("D4 E4 F#4/3 G4 | A4 G4 F#4/3 E4 | D4 F#4/3 A4 F#4/3 | D4:4", "D4"), key = "{D} major"),
            lesson("m-07-04", "Ode to Joy in {G}",
                "Play the theme again in a new hand position.",
                listOf("Start with finger 3 on {B4}.", "Remember the dotted notes: long, then short.", "Keep the same relaxed hand shape you used in {C} position."),
                "Right thumb (1) on {G4}", 76,
                right("B4 B4 C5 D5 | D5 C5 B4 A4 | G4 G4 A4 B4 | B4:1.5 A4:0.5 A4:2 | " +
                    "B4 B4 C5 D5 | D5 C5 B4 A4 | G4 G4 A4 B4 | A4:1.5 G4:0.5 G4:2", "G4"),
                key = "{G} major"),
        ),
        // 8 ------------------------------------------------------------------------------------
        stage(8, "Sharps and Flats", "Use the black keys: sharps are to the right, flats to the left of a white key.",
            lesson("m-08-01", "Half Steps",
                "Play every key from {C4} up to {E4}, white and black.",
                listOf("Half step is the next key, black or white.", "Use finger 2 for {C#4} and finger 4 for {D#4}.", "Play black keys with the tips of your fingers, slightly forward."),
                "Right thumb (1) on {C4}, fingers 2-3-4-5 on the next keys", 50,
                right("C4/1 C#4/2 D4/3 D#4/4 | E4/5 D#4/4 D4/3 C#4/2 | C4/1:4"), key = "{C} chromatic"),
            lesson("m-08-02", "{F} Position and {Bb}",
                "Play {Bb4}, the black key just left of {B4}, with finger 4.",
                listOf("Flat lowers a note by one half step: {Bb4} is just below {B4}.", "Thumb on {F4}; the pinky reaches {C5}.", "Notice that this key signature has one flat."),
                "Right thumb (1) on {F4}, finger 4 on the black key {Bb4}", 60,
                right("F4 G4 A4 Bb4/4 | C5 Bb4/4 A4 G4 | F4:4", "F4"), key = "{F} major"),
            lesson("m-08-03", "Ode to Joy in {D}",
                "Play a tune that uses {F#4} on a regular basis.",
                listOf("Thumb on {D4}; every {F} you play is sharp: {F#4}.", "Finger 3 stays on the black key.", COUNT),
                "Right thumb (1) on {D4}, finger 3 on {F#4}, pinky (5) on {A4}", 76,
                right("F#4/3 F#4/3 G4 A4 | A4 G4 F#4/3 E4 | D4 D4 E4 F#4/3 | F#4/3:1.5 E4:0.5 E4:2 | " +
                    "F#4/3 F#4/3 G4 A4 | A4 G4 F#4/3 E4 | D4 D4 E4 F#4/3 | E4:1.5 D4:0.5 D4:2", "D4"),
                key = "{D} major"),
            lesson("m-08-04", "Jingle Bells in {D}",
                "Play a lively tune with black keys.",
                listOf("The three {F#4} notes are all finger 3.", "After {A4}, your thumb goes back to {D4}.", "Keep a steady, bouncy beat."),
                "Right thumb (1) on {D4}, finger 3 on {F#4}", 80,
                right("F#4/3 F#4/3 F#4/3:2 | F#4/3 F#4/3 F#4/3:2 | F#4/3 A4 D4:1.5 E4:0.5 | F#4/3:4 | " +
                    "G4 G4 G4:1.5 G4:0.5 | G4 F#4/3 F#4/3 F#4/3:0.5 F#4/3:0.5 | F#4/3 E4 E4 F#4/3 | E4:2 A4:2", "D4"),
                key = "{D} major"),
        ),
        // 9 ------------------------------------------------------------------------------------
        stage(9, "Both Hands Together", "Play with both hands: a steady bass and a singing melody.",
            lesson("m-09-01", "Melody and Long Bass Notes",
                "Play a melody in the right hand over long left-hand notes.",
                listOf("Start with the left hand: it plays one note per bar.", "Keep the left hand steady while the right hand moves.", "Left pinky (5) on {C3}, left thumb (1) on {G3}."),
                "Right thumb (1) on {C4}, left pinky (5) on {C3}", 60,
                mix(right("E4 E4 F4 G4 | G4 F4 E4 D4 | C4 C4 D4 E4 | E4:1.5 D4:0.5 D4:2", "C4"),
                    left("C3:4 | G3:4 | C3:4 | G3:4", "C3"))),
            lesson("m-09-02", "Mary with a Bass Note",
                "Add a left-hand bass note to a tune you know.",
                listOf("The bass is {C} in every bar except bars 3 and 7, where it moves to {G} for one bar.", "Play the first beat of every bar with both hands together.", COUNT),
                "Right thumb (1) on {C4}, left pinky (5) on {C3}", 66,
                mix(right(MARY_C, "C4"), left("C3:4 | C3:4 | G3:4 | C3:4 | C3:4 | C3:4 | G3:4 | C3:4", "C3"))),
            lesson("m-09-03", "Steady Left-Hand Pattern",
                "Keep a repeating left-hand pattern (ostinato) going under a slow melody.",
                listOf("The left hand repeats: pinky, thumb, pinky, thumb.", "Let the left hand play on its own like a heartbeat.", "Now add the right hand without changing the left."),
                "Right thumb (1) on {C4}, left pinky (5) on {C3}", 66,
                mix(right("G4:2 E4:2 | F4:2 D4:2 | E4:2 C4:2 | D4:2 G4:2 | C4:4", "C4"),
                    left("C3 G3 C3 G3 | C3 G3 C3 G3 | C3 G3 C3 G3 | C3 G3 C3 G3 | C3 G3 C3 G3", "C3"))),
            lesson("m-09-04", "Ode to Joy, Two Hands",
                "Play the full theme with a left-hand accompaniment.",
                listOf("Practise hands alone first, then together.", "The left hand changes every bar, a note at a time.", "Aim for the same beat in both hands."),
                "Right thumb (1) on {C4}, left pinky (5) on {C3}", 72,
                mix(right(ODE_C, "C4"),
                    left("C3:4 | G3:4 | C3:4 | G3:4 | C3:4 | G3:4 | C3:4 | G3:2 C3:2", "C3"))),
        ),
        // 10 ------------------------------------------------------------------------------------
        stage(10, "Scales and Thumb Crossing", "Play the {C} major scale with thumb crossing, one and two octaves.",
            lesson("m-10-01", "{C} Major Scale, Right Hand",
                "Play {C4} up to {C5} and back, passing your thumb under finger 3.",
                listOf("Fingering up: 1-2-3, thumb under, 1-2-3-4-5.", "Slip the thumb under the hand after finger 3, without twisting your wrist.", "Down: 5-4-3-2-1, then cross finger 3 over the thumb."),
                "Right thumb (1) on {C4}; thumb passes under at {F4}", 60,
                right("C4/1 D4/2 E4/3 F4/1 | G4/2 A4/3 B4/4 C5/5 | B4/4 A4/3 G4/2 F4/1 | E4/3 D4/2 C4/1:2")),
            lesson("m-10-02", "{C} Major Scale, Left Hand",
                "Play {C3} up to {C4} and back with your left hand.",
                listOf("Fingering up: 5-4-3-2-1, then 3-2-1.", "Finger 3 crosses over the thumb on the way up.", "Down: 1-2-3, thumb under, 1-2-3-4-5."),
                "Left pinky (5) on {C3}, thumb (1) on {G3}", 60,
                left("C3/5 D3/4 E3/3 F3/2 | G3/1 A3/3 B3/2 C4/1 | B3/2 A3/3 G3/1 F3/2 | E3/3 D3/4 C3/5:2")),
            lesson("m-10-03", "{C} Major Scale, Two Octaves (RH)",
                "Play the {C} major scale over two octaves with the right hand.",
                listOf("The thumb crosses under at every {F} and every {C}.", "Keep the arm moving smoothly along the keyboard.", "Aim for an even, steady tone."),
                "Right thumb (1) on {C4}; the thumb passes under at every {C} and {F}", 66,
                right("C4/1 D4/2 E4/3 F4/1 G4/2 A4/3 B4/4 C5/1 D5/2 E5/3 F5/1 G5/2 A5/3 B5/4 C6/5:2 " +
                    "B5/4 A5/3 G5/2 F5/1 E5/3 D5/2 C5/1 B4/4 A4/3 G4/2 F4/1 E4/3 D4/2 C4/1:3")),
            lesson("m-10-04", "{C} Major Scale, Two Octaves (LH)",
                "Play {C2} up to {C4} and back with the left hand.",
                listOf("Left thumb lands on each {C}; the next note uses finger 4.", "Same finger numbers in both octaves: 5-4-3-2-1-3-2 | 1-4-3-2-1-3-2 | 1.", "Slow and even: then speed up."),
                "Left pinky (5) on {C2}; the thumb is on {G2}, {C3}, {G3} and {C4}", 66,
                left("C2/5 D2/4 E2/3 F2/2 G2/1 A2/3 B2/2 C3/1 D3/4 E3/3 F3/2 G3/1 A3/3 B3/2 C4/1:2 " +
                    "B3/2 A3/3 G3/1 F3/2 E3/3 D3/4 C3/1 B2/2 A2/3 G2/1 F2/2 E2/3 D2/4 C2/5:3")),
        ),
        // 11 ------------------------------------------------------------------------------------
        // Public-domain folk and classical tunes only (no modern game arrangements, just the old tunes themselves).
        stage(11, "Game Music Roots", "Old public-domain tunes that classic video games are built on.",
            lesson("m-11-01", "Korobeiniki (Russian Folk Song)",
                "Play the old Russian folk song that inspired a famous puzzle game, as a plain traditional melody.",
                listOf("Your five fingers cover {A4} to {E5}: the hand never has to move.", "Notice the long note on {B4} in bar 5, then the quick rise to {E5}.", COUNT),
                "Right thumb (1) on {A4}, finger 5 on {E5}", 60,
                right("E5:2 B4 C5 | D5:2 C5 B4 | A4:2 A4 C5 | E5:2 D5 C5 | B4:3 C5 | D5:2 E5:2 | C5:2 A4:2 | A4:4", "A4"),
                key = "{A} minor"),
            lesson("m-11-02", "Rondo alla Turca (Opening)",
                "Play the lively opening of Mozart's Turkish Rondo, with its quick turning figure.",
                listOf("Each turn is four short notes: {B4} {A4} {G#4} {A4}, then a long note.", "Thumb on the black key {G#4} and finger 5 on {D5}; reach to {E5} with finger 5.", "Count two beats per bar, with the short notes on the half beats: 1 and 2 and."),
                "Right thumb (1) on {G#4}, finger 5 on {D5}", 66,
                right("B4:0.5 A4:0.5 G#4/1:0.5 A4:0.5 | C5:2 | D5:0.5 C5:0.5 B4:0.5 C5:0.5 | E5/5:2 | " +
                    "B4:0.5 A4:0.5 G#4/1:0.5 A4:0.5 | A4:2", "G4"),
                key = "{A} minor", beatsPerBar = 2),
            lesson("m-11-03", "Fur Elise (Main Theme)",
                "Play the famous opening of Beethoven's Fur Elise, right hand only.",
                listOf("The rocking {E5} {D#5} figure uses fingers 5 and 4.", "One beat here is an eighth note, so the quick notes are half a beat each.", "Your hand hops down to {C4} for the broken chords: the finger numbers are written for you."),
                "Right hand over {A4} to {E5}; hop down to {C4} and back", 60,
                right("r:2 E5/5:0.5 D#5/4:0.5 | E5/5:0.5 D#5/4:0.5 E5/5:0.5 B4/2:0.5 D5/4:0.5 C5/3:0.5 | " +
                    "A4/2:1 r:0.5 C4/1:0.5 E4/2:0.5 A4/5:0.5 | B4/2:1 r:0.5 E4/1:0.5 G#4/2:0.5 B4/5:0.5 | " +
                    "C5/1:1 r:1 E5/5:0.5 D#5/4:0.5 | E5/5:0.5 D#5/4:0.5 E5/5:0.5 B4/2:0.5 D5/4:0.5 C5/3:0.5 | " +
                    "A4/2:1 r:0.5 C4/1:0.5 E4/2:0.5 A4/5:0.5 | B4/2:1 r:0.5 E4/1:0.5 C5/4:0.5 B4/3:0.5 | A4/1:3"),
                key = "{A} minor", beatsPerBar = 3),
            lesson("m-11-04", "In the Hall of the Mountain King (Theme)",
                "Play Grieg's creeping theme: it starts quietly and slowly builds.",
                listOf("Climb {A4} to {E5} with fingers 1 to 5, then step back to {C5} and finish on {E5}.", "Use finger 4 on the black key {D#5}: it gives the tune its spooky sound.", "Play short and light at first, like creeping on tiptoe."),
                "Right thumb (1) on {A4}, finger 4 reaches the black key {D#5}", 76,
                right("A4:1 B4:1 C5:1 D5:1 E5:1 C5:1 E5:2 | D#5/4:1 B4/2:1 D#5/4:2 | " +
                    "A4:1 B4:1 C5:1 D5:1 E5:1 C5:1 E5:2 | D#5/4:1 B4/2:1 D#5/4:2 | A4:4", "A4"),
                key = "{A} minor"),
        ),
    )
}
