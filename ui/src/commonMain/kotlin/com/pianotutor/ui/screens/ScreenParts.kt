package com.pianotutor.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Minimum touch target edge for tablets. */
internal val MinTarget = 48.dp

internal val StarGold = Color(0xFFFFB300)

/** Master sound switch: lit when the app makes sound, dim when muted (so a real keyboard can be heard alone). */
@Composable
fun MuteToggle(muted: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    PillToggle(if (muted) "\uD83D\uDD07 Muted" else "\uD83D\uDD0A Sound", !muted, onToggle, modifier)
}

/** Rounded on/off button with a >= 48dp touch target. */
@Composable
fun PillToggle(label: String, checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = MinTarget),
        shape = RoundedCornerShape(24.dp),
        color = if (checked) colors.primaryContainer else colors.surfaceVariant,
        contentColor = if (checked) colors.onPrimaryContainer else colors.onSurfaceVariant,
    ) {
        Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}

/** "★★☆" style rating. */
@Composable
fun StarsText(stars: Int, max: Int = 3, size: TextUnit = 20.sp, modifier: Modifier = Modifier) {
    val dim = MaterialTheme.colorScheme.outline
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = StarGold)) { append("★".repeat(stars.coerceIn(0, max))) }
        withStyle(SpanStyle(color = dim)) { append("☆".repeat(max - stars.coerceIn(0, max))) }
    }
    Text(text, fontSize = size, modifier = modifier, maxLines = 1)
}

/** Small labelled number card. */
@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Top bar of the secondary screens: back button, title, optional trailing actions. */
@Composable
fun ScreenTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier = modifier.heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.heightIn(min = MinTarget).width(MinTarget)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(top = 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
internal fun HSpace(w: Int) = Spacer(Modifier.width(w.dp))
