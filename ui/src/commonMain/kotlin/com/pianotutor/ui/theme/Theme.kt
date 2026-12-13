package com.pianotutor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.pianotutor.music.Hand

/** Palette shared by all piano components. */
object AppColors {
    val Background = Color(0xFF1A1411)
    val Surface = Color(0xFF241C17)
    val SurfaceHigh = Color(0xFF30261F)
    val SurfaceHighest = Color(0xFF3B2F27)
    val OnSurface = Color(0xFFF3E9DC)
    val OnSurfaceMuted = Color(0xFFBFB1A0)

    val RightHand = Color(0xFFFF9A3C)
    val LeftHand = Color(0xFF3FB8D6)
    val Accent = Color(0xFFFFC857)

    val Correct = Color(0xFF5CCB7A)
    val Wrong = Color(0xFFE5484D)
    val EarlyLate = Color(0xFFF2B33D)

    val IvoryKey = Color(0xFFFBF6EC)
    val IvoryKeyShade = Color(0xFFE7DECB)
    val EbonyKey = Color(0xFF241D19)
    val EbonyKeyHighlight = Color(0xFF4A3F38)

    val Paper = Color(0xFFF4EBDD)
    val Ink = Color(0xFF2B2420)
    val InkMuted = Color(0xFF8C7F72)
    val InkCorrect = Color(0xFF2E9E54)
    val InkWrong = Color(0xFFB3363B)
    val InkEarlyLate = Color(0xFFC77D0A)
    val InkRightHand = Color(0xFFD9680E)
    val InkLeftHand = Color(0xFF1E8FAE)
}

fun handColor(hand: Hand): Color = if (hand == Hand.RIGHT) AppColors.RightHand else AppColors.LeftHand

val AppDarkColorScheme = darkColorScheme(
    primary = AppColors.Accent,
    onPrimary = Color(0xFF2B1D00),
    primaryContainer = Color(0xFF5A4300),
    onPrimaryContainer = Color(0xFFFFE3A3),
    secondary = AppColors.LeftHand,
    onSecondary = Color(0xFF00212A),
    tertiary = AppColors.Correct,
    onTertiary = Color(0xFF00210D),
    error = AppColors.Wrong,
    background = AppColors.Background,
    onBackground = AppColors.OnSurface,
    surface = AppColors.Surface,
    onSurface = AppColors.OnSurface,
    surfaceVariant = AppColors.SurfaceHigh,
    onSurfaceVariant = AppColors.OnSurfaceMuted,
    surfaceContainer = AppColors.SurfaceHigh,
    surfaceContainerHigh = AppColors.SurfaceHighest,
    surfaceContainerHighest = AppColors.SurfaceHighest,
    outline = Color(0xFF7A6C5F),
)

/** Tablet-sized type scale (bigger than the phone defaults). */
val AppTypography: Typography = Typography().let { d ->
    d.copy(
        displayLarge = d.displayLarge.copy(fontSize = 64.sp),
        headlineMedium = d.headlineMedium.copy(fontSize = 32.sp),
        titleLarge = d.titleLarge.copy(fontSize = 26.sp),
        titleMedium = d.titleMedium.copy(fontSize = 20.sp),
        bodyLarge = d.bodyLarge.copy(fontSize = 18.sp),
        bodyMedium = d.bodyMedium.copy(fontSize = 16.sp),
        labelLarge = d.labelLarge.copy(fontSize = 16.sp),
        labelMedium = d.labelMedium.copy(fontSize = 14.sp),
    )
}

