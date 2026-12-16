package com.example.ui.stitch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.ParsedStitchBlueprint

@Composable
fun StitchCanvasPreview(
    blueprint: ParsedStitchBlueprint,
    selectedChip: String?,
    onSelectChip: (String?) -> Unit,
    onPrimaryCtaClicked: (String) -> Unit,
    modifier: Modifier = Modifier,
    syncLiveTheme: Boolean = false
) {
    val extras = LocalDevThemeExtras.current
    val accent = if (syncLiveTheme) {
        MaterialTheme.colorScheme.primary
    } else {
        parseHexColor(blueprint.entity.accentHex, MaterialTheme.colorScheme.primary)
    }
    val secondaryAccent = if (syncLiveTheme) {
        MaterialTheme.colorScheme.secondary
    } else {
        accent
    }
    val tertiaryAccent = if (syncLiveTheme) {
        MaterialTheme.colorScheme.tertiary
    } else {
        accent
    }
    val canvasSurface = if (syncLiveTheme) {
        MaterialTheme.colorScheme.surface
    } else {
        parseHexColor(blueprint.entity.surfaceHex, Color(0xFF0F141D))
    }
    val canvasBg = if (syncLiveTheme) {
        MaterialTheme.colorScheme.background
    } else {
        Color(
            red = (canvasSurface.red * 0.65f).coerceIn(0f, 1f),
            green = (canvasSurface.green * 0.65f).coerceIn(0f, 1f),
            blue = (canvasSurface.blue * 0.65f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF09090B) else Color(0xFFFAFAFA)
    val isLightCanvas = canvasSurface.luminance() > 0.52f
    val canvasForeground = if (syncLiveTheme) MaterialTheme.colorScheme.onSurface else if (isLightCanvas) Color(0xFF0F172A) else Color.White
    val canvasMuted = if (syncLiveTheme) MaterialTheme.colorScheme.onSurfaceVariant else if (isLightCanvas) Color(0xFF475569) else Color(0xFF94A3B8)
    val cardHairline = if (isLightCanvas) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.1f)

    val filteredCards = if (selectedChip.isNullOrBlank()) {
        blueprint.cards
    } else {
        val exact = blueprint.cards.filter { it.category.equals(selectedChip, ignoreCase = true) }
        exact.ifEmpty { blueprint.cards }
    }

    // Mobile Device Frame
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = canvasBg,
        border = BorderStroke(2.dp, accent.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Simulated Device Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "9:41",
                    style = MaterialTheme.typography.labelSmall,
                    color = canvasForeground
                )
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(if (isLightCanvas) Color(0xFF1E293B) else Color(0xFF020617))
                )
                Text(
                    text = "STITCH",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hero Header Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                canvasSurface,
                                accent.copy(alpha = 0.22f)
                            )
                        )
                    )
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Text(
                        text = blueprint.entity.heroEyebrow.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = blueprint.entity.heroTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = canvasForeground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = blueprint.entity.heroSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = canvasMuted
                    )
                }
            }

            // Metrics Strip
            if (blueprint.metrics.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    blueprint.metrics.take(3).forEach { metric ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = canvasSurface,
                            border = BorderStroke(1.dp, cardHairline),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = metric.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = canvasMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = metric.value,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = canvasForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (metric.delta.isNotBlank()) {
                                    Text(
                                        text = metric.delta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tertiaryAccent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Filter Chips
            if (blueprint.chips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    blueprint.chips.forEach { chip ->
                        val isSelected = chip == selectedChip
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) accent else canvasSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) accent else cardHairline
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectChip(chip) }
                        ) {
                            Text(
                                text = chip,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) onAccent else canvasForeground,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Interactive Content Cards
            if (filteredCards.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredCards.take(4).forEach { card ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = canvasSurface,
                            border = BorderStroke(1.dp, cardHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = card.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = canvasForeground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = card.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = canvasMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (card.badge.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = secondaryAccent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = card.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryAccent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary CTA Button inside Canvas
            Button(
                onClick = { onPrimaryCtaClicked(blueprint.entity.primaryCta) },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = blueprint.entity.primaryCta,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (syncLiveTheme) {
                    "Live Studio: ${extras.spec.name} • ${extras.activeTokens.primaryHex}"
                } else {
                    "Theme Sync: ${extras.spec.name} • Accent ${blueprint.entity.accentHex}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF64748B),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}
