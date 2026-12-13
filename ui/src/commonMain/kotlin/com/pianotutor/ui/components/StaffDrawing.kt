package com.pianotutor.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

/** Vertical mapping of staff steps to pixels. s = distance between two staff lines. */
internal class StaffGeom(
    val layout: StaffLayout,
    val s: Float,
    val topY: Float,
    val topStep: Int,
    val bottomStep: Int,
) {
    fun y(step: Int): Float = topY + (topStep - step) * s / 2f
    val bottomY: Float get() = y(bottomStep)

    /** (bottomLine, topLine) of the staff a note belongs to. */
    fun rangeFor(treble: Boolean): Pair<Int, Int> = when (layout) {
        StaffLayout.TREBLE -> StaffSteps.TREBLE_BOTTOM to StaffSteps.TREBLE_TOP
        StaffLayout.BASS -> StaffSteps.BASS_BOTTOM to StaffSteps.BASS_TOP
        StaffLayout.GRAND ->
            if (treble) StaffSteps.TREBLE_BOTTOM to StaffSteps.TREBLE_TOP
            else StaffSteps.BASS_BOTTOM to StaffSteps.BASS_TOP
    }

    fun staves(): List<Pair<Int, Int>> = when (layout) {
        StaffLayout.TREBLE -> listOf(rangeFor(true))
        StaffLayout.BASS -> listOf(rangeFor(false))
        StaffLayout.GRAND -> listOf(rangeFor(true), rangeFor(false))
    }

    /** Top of the highest staff line and bottom of the lowest one. */
    val systemTopY: Float get() = y(staves().first().second)
    val systemBottomY: Float get() = y(staves().last().first)
}

/** Picks the vertical scale and extent so that the staff fits [heightPx], including all notes. */
internal fun fitStaff(
    layout: StaffLayout,
    minStep: Int,
    maxStep: Int,
    topExtraRows: Float,
    bottomExtraRows: Float,
    heightPx: Float,
    maxLineSpacingPx: Float,
): StaffGeom {
    val (defTop, defBottom) = when (layout) {
        StaffLayout.TREBLE -> 12 to -1
        StaffLayout.BASS -> 1 to -12
        StaffLayout.GRAND -> 12 to -12
    }
    val topStep = maxOf(defTop, maxStep + 2)
    val bottomStep = minOf(defBottom, minStep - 2)
    val units = (topStep - bottomStep) / 2f + topExtraRows + bottomExtraRows
    val s = minOf(heightPx * 0.96f / units, maxLineSpacingPx).coerceAtLeast(4f)
    val totalH = units * s
    val topY = (heightPx - totalH) / 2f + topExtraRows * s
    return StaffGeom(layout, s, topY, topStep, bottomStep)
}

internal fun DrawScope.drawStaffLines(geom: StaffGeom, left: Float, right: Float, color: Color) {
    val w = (geom.s * 0.07f).coerceAtLeast(1f)
    for ((bottom, top) in geom.staves()) {
        var step = bottom
        while (step <= top) {
            val y = geom.y(step)
            drawLine(color, Offset(left, y), Offset(right, y), w)
            step += 2
        }
    }
    // system bar line at the left, joining both staves on a grand staff
    drawLine(color, Offset(left, geom.systemTopY), Offset(left, geom.systemBottomY), w * 1.6f)
}

/** Simple curly brace for the grand staff, drawn left of x. */
internal fun DrawScope.drawBrace(geom: StaffGeom, x: Float, color: Color) {
    val top = geom.systemTopY
    val bottom = geom.systemBottomY
    val mid = (top + bottom) / 2f
    val s = geom.s
    val p = Path().apply {
        moveTo(x, top)
        cubicTo(x - s * 1.1f, top + (mid - top) * 0.25f, x - s * 0.2f, mid - (mid - top) * 0.35f, x - s * 0.9f, mid)
        cubicTo(x - s * 0.2f, mid + (bottom - mid) * 0.35f, x - s * 1.1f, bottom - (bottom - mid) * 0.25f, x, bottom)
    }
    drawPath(p, color, style = Stroke(s * 0.22f, cap = StrokeCap.Round))
}

/** G clef; its spiral is centred on the G line (step 4). x = stem x. */
internal fun DrawScope.drawTrebleClef(geom: StaffGeom, x: Float, color: Color) {
    val s = geom.s
    val gy = geom.y(StaffSteps.TREBLE_G_LINE)
    fun px(u: Float) = x + u * s
    fun py(v: Float) = gy + v * s
    val spiral = Path().apply {
        moveTo(px(0.0f), py(-1.6f))
        cubicTo(px(1.3f), py(-1.4f), px(1.5f), py(0.9f), px(0.3f), py(1.1f))
        cubicTo(px(-0.8f), py(1.3f), px(-1.2f), py(-0.4f), px(-0.3f), py(-0.9f))
        cubicTo(px(0.4f), py(-1.3f), px(0.8f), py(-0.3f), px(0.2f), py(0.1f))
    }
    val stem = Path().apply {
        moveTo(px(-0.55f), py(2.75f))
        cubicTo(px(-0.55f), py(3.6f), px(0.4f), py(3.5f), px(0.35f), py(2.5f))
        lineTo(px(0.1f), py(-2.6f))
        cubicTo(px(0.0f), py(-3.6f), px(0.2f), py(-4.5f), px(0.7f), py(-4.4f))
        cubicTo(px(1.2f), py(-4.2f), px(1.0f), py(-3.3f), px(0.2f), py(-2.4f))
    }
    val st = Stroke(s * 0.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(spiral, color, style = st)
    drawPath(stem, color, style = st)
    drawCircle(color, s * 0.2f, Offset(px(-0.55f), py(2.75f)))
}

/** F clef; its dot sits on the F line (step -4). x = left edge of the clef. */
internal fun DrawScope.drawBassClef(geom: StaffGeom, x: Float, color: Color) {
    val s = geom.s
    val fy = geom.y(StaffSteps.BASS_F_LINE)
    fun px(u: Float) = x + u * s
    fun py(v: Float) = fy + v * s
    val curve = Path().apply {
        moveTo(px(0.2f), py(-0.1f))
        cubicTo(px(0.3f), py(-1.1f), px(2.0f), py(-1.1f), px(2.0f), py(0.4f))
        cubicTo(px(2.0f), py(1.7f), px(1.0f), py(2.5f), px(-0.3f), py(3.3f))
    }
    drawPath(curve, color, style = Stroke(s * 0.3f, cap = StrokeCap.Round))
    drawCircle(color, s * 0.42f, Offset(px(0.1f), py(0f)))
    drawCircle(color, s * 0.2f, Offset(px(2.9f), py(-0.5f)))
    drawCircle(color, s * 0.2f, Offset(px(2.9f), py(0.5f)))
}

internal fun DrawScope.drawSharp(cx: Float, cy: Float, s: Float, color: Color) {
    val thin = (s * 0.07f).coerceAtLeast(1f)
    drawLine(color, Offset(cx - s * 0.18f, cy - s * 1.0f), Offset(cx - s * 0.18f, cy + s * 1.1f), thin)
    drawLine(color, Offset(cx + s * 0.18f, cy - s * 1.1f), Offset(cx + s * 0.18f, cy + s * 1.0f), thin)
    drawLine(color, Offset(cx - s * 0.42f, cy - s * 0.1f), Offset(cx + s * 0.42f, cy - s * 0.4f), s * 0.2f)
    drawLine(color, Offset(cx - s * 0.42f, cy + s * 0.4f), Offset(cx + s * 0.42f, cy + s * 0.1f), s * 0.2f)
}

internal fun DrawScope.drawNoteHead(cx: Float, cy: Float, s: Float, open: Boolean, color: Color) {
    val w = s * 1.3f
    val h = s * 0.92f
    rotate(-22f, Offset(cx, cy)) {
        if (open) {
            drawOval(color, Offset(cx - w / 2f + s * 0.1f, cy - h / 2f + s * 0.1f), Size(w - s * 0.2f, h - s * 0.2f), style = Stroke(s * 0.2f))
        } else {
            drawOval(color, Offset(cx - w / 2f, cy - h / 2f), Size(w, h))
        }
    }
}

/**
 * Draws one chord (or single note) on one staff, centred on [cx]: heads (seconds displaced), ledger lines,
 * accidentals, dots, stem and flags. [midis] ascending.
 */
internal fun DrawScope.drawNotePart(
    geom: StaffGeom,
    midis: List<Int>,
    treble: Boolean,
    cx: Float,
    shape: NoteShape,
    color: Color,
    ledgerColor: Color = color,
) {
    if (midis.isEmpty()) return
    val s = geom.s
    val steps = midis.map { staffStep(it) }
    val (bottom, top) = geom.rangeFor(treble)
    val middle = (bottom + top) / 2
    val stemUp = (steps.min() + steps.max()) / 2.0 < middle
    val headW = s * 1.3f

    // displaced heads for seconds
    val displaced = BooleanArray(midis.size)
    if (stemUp) {
        for (i in 1 until midis.size) if (steps[i] - steps[i - 1] == 1 && !displaced[i - 1]) displaced[i] = true
    } else {
        for (i in midis.size - 2 downTo 0) if (steps[i + 1] - steps[i] == 1 && !displaced[i + 1]) displaced[i] = true
    }
    val anyDisplaced = displaced.any { it }

    // ledger lines
    val ledger = steps.flatMap { ledgerLineSteps(it, bottom, top) }.toSortedSet()
    val ledgerHalf = headW * if (anyDisplaced) 1.5f else 0.95f
    for (l in ledger) {
        val y = geom.y(l)
        drawLine(ledgerColor, Offset(cx - ledgerHalf, y), Offset(cx + ledgerHalf, y), (s * 0.08f).coerceAtLeast(1f))
    }

    // heads
    midis.forEachIndexed { i, _ ->
        val dx = when {
            !displaced[i] -> 0f
            stemUp -> headW * 0.95f
            else -> -headW * 0.95f
        }
        drawNoteHead(cx + dx, geom.y(steps[i]), s, shape.open, color)
    }

    // accidentals, from the top note down; alternate columns for close neighbours
    var lastAccStep = Int.MIN_VALUE
    var col = 0
    var accCount = 0
    val accLeft = cx - headW * (if (anyDisplaced && !stemUp) 1.9f else 1.1f)
    for (i in midis.indices.reversed()) {
        if (!needsSharp(midis[i])) continue
        col = if (accCount > 0 && lastAccStep - steps[i] < 6) (col + 1) % 2 else 0
        drawSharp(accLeft - col * s * 0.95f, geom.y(steps[i]), s, color)
        lastAccStep = steps[i]
        accCount++
    }

    // dots
    if (shape.dots > 0) {
        val dotX = cx + headW * (if (anyDisplaced && stemUp) 1.9f else 0.95f)
        for (st in steps.toSortedSet()) {
            val y = if (st % 2 == 0) geom.y(st) - s * 0.5f else geom.y(st)
            drawCircle(color, s * 0.17f, Offset(dotX, y))
        }
    }

    // stem and flags
    if (shape.stem) {
        val stemW = (s * 0.1f).coerceAtLeast(1.5f)
        val low = steps.min()
        val high = steps.max()
        if (stemUp) {
            val x = cx + headW / 2f - stemW / 2f
            val tip = minOf(geom.y(high) - s * 3.4f, geom.y(middle))
            drawLine(color, Offset(x, geom.y(low)), Offset(x, tip), stemW)
            for (f in 0 until shape.flags) {
                val y0 = tip + f * s * 0.85f
                val p = Path().apply {
                    moveTo(x, y0)
                    cubicTo(x + s * 0.1f, y0 + s * 0.9f, x + s * 1.2f, y0 + s * 1.1f, x + s * 0.9f, y0 + s * 2.3f)
                }
                drawPath(p, color, style = Stroke(s * 0.3f, cap = StrokeCap.Round))
            }
        } else {
            val x = cx - headW / 2f + stemW / 2f
            val tip = maxOf(geom.y(low) + s * 3.4f, geom.y(middle))
            drawLine(color, Offset(x, geom.y(high)), Offset(x, tip), stemW)
            for (f in 0 until shape.flags) {
                val y0 = tip - f * s * 0.85f
                val p = Path().apply {
                    moveTo(x, y0)
                    cubicTo(x + s * 0.1f, y0 - s * 0.9f, x + s * 1.2f, y0 - s * 1.1f, x + s * 0.9f, y0 - s * 2.3f)
                }
                drawPath(p, color, style = Stroke(s * 0.3f, cap = StrokeCap.Round))
            }
        }
    }
}
