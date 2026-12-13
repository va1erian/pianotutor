package com.pianotutor.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.pianotutor.music.Notes
import com.pianotutor.ui.theme.AppColors
import com.pianotutor.ui.theme.handColor

/**
 * Multi-touch piano keyboard. Fills its modifier size; the roll above must use the same width
 * and the same lowMidi/highMidi to line up.
 */
@Composable
fun PianoKeyboard(
    modifier: Modifier,
    lowMidi: Int,
    highMidi: Int,
    pressed: Set<Int>,
    expected: Set<Int>,
    wrong: Set<Int>,
    fingerHints: Map<Int, FingerHint>,
    showNoteNames: Boolean,
    showHands: Boolean,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
) {
    val measurer = rememberTextMeasurer(cacheSize = 256)
    val layoutCache = remember { KeyLayoutCache() }
    val downState by rememberUpdatedState(onKeyDown)
    val upState by rememberUpdatedState(onKeyUp)
    val pulse = rememberInfiniteTransition(label = "expectedPulse").animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )

    Canvas(
        modifier = modifier
            .pointerInput(lowMidi, highMidi) {
                // pointer -> key it currently holds, and how many pointers hold each key
                val active = HashMap<PointerId, Int>()
                val holds = HashMap<Int, Int>()
                fun press(m: Int) {
                    val c = holds[m] ?: 0
                    holds[m] = c + 1
                    if (c == 0) downState(m)
                }
                fun release(m: Int) {
                    val c = holds[m] ?: return
                    if (c <= 1) { holds.remove(m); upState(m) } else holds[m] = c - 1
                }
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val layout = KeyLayout(lowMidi, highMidi, size.width.toFloat())
                            for (ch in event.changes) {
                                if (ch.pressed) {
                                    val m = layout.midiAt(ch.position.x, ch.position.y, size.height.toFloat())
                                    val prev = active[ch.id]
                                    if (m != prev) {
                                        if (prev != null) release(prev)
                                        if (m != null) { active[ch.id] = m; press(m) } else active.remove(ch.id)
                                    }
                                    ch.consume()
                                } else {
                                    val prev = active.remove(ch.id)
                                    if (prev != null) { release(prev); ch.consume() }
                                }
                            }
                        }
                    }
                } finally {
                    // composition left / range changed: never leave a note stuck
                    active.values.toList().forEach { release(it) }
                    active.clear()
                }
            },
    ) {
        val layout = layoutCache.get(lowMidi, highMidi, size.width)
        val pulseValue = if (expected.isNotEmpty()) pulse.value else 1f
        val radius = (layout.whiteWidth * 0.16f).coerceIn(4f, 14f)
        val labelSize = (layout.whiteWidth * 0.30f)
        val labelSp = (labelSize / density / fontScale).coerceIn(9f, 20f).sp

        // white keys
        for (m in layout.low..layout.high) {
            if (Notes.isBlack(m)) continue
            drawKey(layout, m, false, size.height, radius, pressed, expected, wrong, showHands, fingerHints, pulseValue)
        }
        // soft shadow under the black keys, then black keys
        for (m in layout.low..layout.high) {
            if (!Notes.isBlack(m)) continue
            drawKey(layout, m, true, size.height, radius, pressed, expected, wrong, showHands, fingerHints, pulseValue)
        }
        // labels on top
        for (m in layout.low..layout.high) {
            val black = Notes.isBlack(m)
            drawKeyDecor(layout, m, black, size.height, measurer, labelSp, showNoteNames, showHands, fingerHints, expected)
        }
    }
}

private fun DrawScope.drawKey(
    layout: KeyLayout,
    midi: Int,
    black: Boolean,
    totalHeight: Float,
    radius: Float,
    pressed: Set<Int>,
    expected: Set<Int>,
    wrong: Set<Int>,
    showHands: Boolean,
    hints: Map<Int, FingerHint>,
    pulse: Float,
) {
    val gap = 1.5f
    val x = layout.left(midi)
    val w = layout.width(midi)
    val h = if (black) totalHeight * BLACK_KEY_HEIGHT_FRACTION else totalHeight
    val isPressed = midi in pressed
    val isWrong = midi in wrong
    val isExpected = midi in expected
    val glow = if (showHands) hints[midi]?.let { handColor(it.hand) } ?: AppColors.Accent else AppColors.Accent

    val topColor: Color
    val bottomColor: Color
    if (black) {
        topColor = AppColors.EbonyKey
        bottomColor = AppColors.EbonyKeyHighlight
    } else {
        topColor = AppColors.IvoryKey
        bottomColor = AppColors.IvoryKeyShade
    }
    var top = topColor
    var bottom = bottomColor
    if (isExpected) {
        top = lerp(topColor, glow, if (black) 0.85f * pulse else 0.55f * pulse)
        bottom = lerp(bottomColor, glow, 0.95f * pulse)
    }
    if (isPressed) {
        top = lerp(top, if (black) Color(0xFF7A6A5E) else Color(0xFFCDBFA8), 0.55f)
        bottom = lerp(bottom, if (black) Color(0xFF5E5047) else Color(0xFFB8A88F), 0.55f)
    }
    if (isWrong) {
        top = lerp(top, AppColors.Wrong, 0.85f)
        bottom = lerp(bottom, AppColors.Wrong, 0.95f)
    }
    // top rounded corners are pushed above the viewport so only the bottom corners show
    val topLeft = Offset(x + gap / 2f, -radius + if (isPressed && !black) 2f else 0f)
    val sz = Size(w - gap, h - topLeft.y)
    clipRect(0f, 0f, size.width, totalHeight) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(top, bottom), startY = topLeft.y, endY = topLeft.y + sz.height),
        topLeft = topLeft,
        size = sz,
        cornerRadius = CornerRadius(radius, radius),
    )
    if (!black) {
        drawRoundRect(
            color = Color(0x33000000),
            topLeft = topLeft,
            size = sz,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(1f),
        )
    }
    if (isExpected) {
        drawRoundRect(
            color = glow.copy(alpha = 0.9f * pulse),
            topLeft = topLeft,
            size = sz,
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(3.5f),
        )
    }
    }
}

private fun DrawScope.drawKeyDecor(
    layout: KeyLayout,
    midi: Int,
    black: Boolean,
    totalHeight: Float,
    measurer: TextMeasurer,
    labelSp: TextUnit,
    showNoteNames: Boolean,
    showHands: Boolean,
    hints: Map<Int, FingerHint>,
    expected: Set<Int>,
) {
    val cx = layout.centerX(midi)
    val keyH = if (black) totalHeight * BLACK_KEY_HEIGHT_FRACTION else totalHeight
    val badgeR = (layout.whiteWidth * (if (black) 0.26f else 0.30f)).coerceIn(8f, 26f)

    // finger number badge
    val hint = hints[midi]
    if (showHands && hint?.finger != null) {
        val cy = if (black) keyH - badgeR * 1.5f else keyH * 0.66f
        val c = handColor(hint.hand)
        drawCircle(Color(0xFF2A211B), radius = badgeR + 2f, center = Offset(cx, cy))
        drawCircle(c, radius = badgeR, center = Offset(cx, cy))
        val res = measurer.measure(
            hint.finger.toString(),
            TextStyle(color = Color(0xFF2A211B), fontSize = (badgeR * 1.35f / density / fontScale).sp, fontWeight = FontWeight.Bold),
        )
        drawText(res, topLeft = Offset(cx - res.size.width / 2f, cy - res.size.height / 2f))
    }

    // note name
    if (showNoteNames && (!black || layout.blackWidth >= 24f)) {
        val isExp = midi in expected
        val color = when {
            black -> Color(0xFFF3E9DC)
            isExp -> Color(0xFF2A211B)
            else -> Color(0xFF6A5C50)
        }
        val fs = if (black) (labelSp.value * 0.78f).sp else labelSp
        val res = measurer.measure(
            Notes.name(midi, withOctave = false),
            TextStyle(color = color, fontSize = fs, fontWeight = FontWeight.SemiBold),
        )
        // keep names inside narrow keys
        val maxW = (if (black) layout.blackWidth else layout.whiteWidth) - 2f
        val fit = if (res.size.width > maxW) maxW / res.size.width else 1f
        val ty = keyH - res.size.height - (if (black) 6f else 10f)
        scale(fit, Offset(cx, ty + res.size.height)) {
            drawText(res, topLeft = Offset(cx - res.size.width / 2f, ty))
        }
    }
}

/** Reuses the key geometry between frames; it only changes when the range or the width changes. */
private class KeyLayoutCache {
    private var low = Int.MIN_VALUE
    private var high = Int.MIN_VALUE
    private var width = -1f
    private var layout: KeyLayout? = null

    fun get(lowMidi: Int, highMidi: Int, widthPx: Float): KeyLayout {
        val cached = layout
        if (cached != null && low == lowMidi && high == highMidi && width == widthPx) return cached
        return KeyLayout(lowMidi, highMidi, widthPx).also { layout = it; low = lowMidi; high = highMidi; width = widthPx }
    }
}
