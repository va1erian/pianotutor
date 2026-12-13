package com.pianotutor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.dp
import com.pianotutor.ui.theme.AppColors

/** One note on a staff with the proper clef (treble from middle C up, bass below), for the reading drill. */
@Composable
fun SingleNoteStaff(modifier: Modifier, midi: Int) {
    Canvas(modifier) {
        drawRoundRect(AppColors.Paper, cornerRadius = CornerRadius(16.dp.toPx()), size = size)
        val kind = if (isTrebleNote(midi)) StaffLayout.TREBLE else StaffLayout.BASS
        val step = staffStep(midi)
        val geom = fitStaff(kind, step, step, 0.3f, if (kind == StaffLayout.TREBLE) 1.2f else 0.3f, size.height, 26.dp.toPx())
        val s = geom.s
        val left = size.width * 0.06f
        val right = size.width * 0.94f
        drawStaffLines(geom, left, right, AppColors.Ink)
        if (kind == StaffLayout.TREBLE) drawTrebleClef(geom, left + s * 1.8f, AppColors.Ink)
        else drawBassClef(geom, left + s * 0.5f, AppColors.Ink)
        drawLine(AppColors.Ink, androidx.compose.ui.geometry.Offset(right, geom.systemTopY),
            androidx.compose.ui.geometry.Offset(right, geom.systemBottomY), (s * 0.16f).coerceAtLeast(2f))
        val cx = left + (right - left) * 0.62f
        drawNotePart(geom, listOf(midi), kind == StaffLayout.TREBLE, cx, noteShapeFor(1.0), AppColors.Ink)
    }
}
