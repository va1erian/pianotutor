package com.pianotutor.content

/**
 * One page of the keyboard-orientation mini-lesson. Texts use LessonText tokens (render before display).
 * [highlightMidi]: keys to highlight on the keyboard.
 * [prompt]: keys the learner must press (all of them, any order); null = just read and continue.
 */
data class OrientationStep(val title: String, val text: String, val highlightMidi: Set<Int>, val prompt: Set<Int>?)

object Orientation {
    val steps: List<OrientationStep> = listOf(
        OrientationStep(
            "Welcome to the keyboard",
            "Pianos have white and black keys. Low notes are on the left, high notes are on the right. Press any key to hear it.",
            emptySet(), null),
        OrientationStep(
            "Black keys come in groups",
            "Look at the black keys: they come in groups of two and groups of three. These two black keys form a group of two.",
            setOf(61, 63), null),
        OrientationStep(
            "Groups of three",
            "And here is a group of three black keys. Groups of two and three repeat all along the keyboard.",
            setOf(66, 68, 70), null),
        OrientationStep(
            "Find middle {C} ({C4})",
            "{C} is the white key just to the left of a group of two black keys. Find the group of two nearest the middle of the keyboard and press the white key on its left: that is middle {C} ({C4}).",
            setOf(60), setOf(60)),
        OrientationStep(
            "Find {D4}",
            "{D} sits between the two black keys of the group of two, to the right of {C4}. Press {D4}.",
            setOf(62), setOf(62)),
        OrientationStep(
            "Find {E4}",
            "{E} is the white key just to the right of the group of two black keys. Press {E4}.",
            setOf(64), setOf(64)),
        OrientationStep(
            "Find {F4}",
            "{F} is the white key just to the left of a group of three black keys. There is no black key between {E4} and {F4}. Press {F4}.",
            setOf(65), setOf(65)),
        OrientationStep(
            "Find {G4}, {A4} and {B4}",
            "{G4} and {A4} sit between the black keys of the group of three, and {B4} is the white key just to the right of that group. Press all three.",
            setOf(67, 69, 71), setOf(67, 69, 71)),
        OrientationStep(
            "Find every {C}",
            "The same white keys repeat every octave. Find three {C} keys: {C3}, {C4} and {C5}. Press all three.",
            setOf(48, 60, 72), setOf(48, 60, 72)),
        OrientationStep(
            "Name the white keys",
            "Seven white keys, then the pattern repeats: {C4}, {D4}, {E4}, {F4}, {G4}, {A4}, {B4}. Press them from {C4} up to {B4}, in any order.",
            setOf(60, 62, 64, 65, 67, 69, 71), setOf(60, 62, 64, 65, 67, 69, 71)),
        OrientationStep(
            "Black keys: sharps and flats",
            "Each black key has two names. The black key to the right of {C4} is {C#4} (sharp = higher) and also {Db4} (flat = lower). Press it.",
            setOf(61), setOf(61)),
        OrientationStep(
            "Higher and lower",
            "Notes to the right sound higher; notes to the left sound lower. Press the {C} one octave above middle {C} ({C5}), then you are ready.",
            setOf(72), setOf(72)),
        OrientationStep(
            "Hand placement",
            "Place your right thumb (1) on {C4} and rest the other fingers on {D4}, {E4}, {F4}, {G4}. Your left pinky (5) goes on {C3}. Press {C4} with your thumb to finish.",
            setOf(60, 62, 64, 65, 67, 48), setOf(60)),
    )
}
