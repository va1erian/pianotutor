package com.pianotutor.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.pianotutor.ui.theme.AppDarkColorScheme
import com.pianotutor.ui.theme.AppTypography

/** The app is dark-only (warm dark scheme) with a tablet-sized type scale. */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppDarkColorScheme, typography = AppTypography, content = content)
}
