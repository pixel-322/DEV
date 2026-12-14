package com.example.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun Modifier.dev25DStage(): Modifier {
    val bg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val isDark = LocalDevThemeExtras.current.isDark

    return this.drawBehind {
        if (isDark) {
            // Deep obsidian base with subtle volcanic depth vignette
            val deepVoid = lerp(bg, Color.Black, 0.32f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(bg, lerp(bg, deepVoid, 0.45f), deepVoid)
                )
            )
            // Soft upper obsidian ice-cobalt atmospheric specular bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.085f),
                        primary.copy(alpha = 0.025f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.08f),
                    radius = size.maxDimension * 0.62f
                ),
                radius = size.maxDimension * 0.62f,
                center = Offset(size.width * 0.5f, size.height * 0.08f)
            )
            // Subtle warm amber counter-glow near the lower edge
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.92f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.88f, size.height * 0.92f)
            )
        } else {
            drawRect(color = bg)
        }
    }
}

@Composable
fun Surface25D(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LocalDevThemeExtras.current.animatedCardRadius),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    accentRimColor: Color? = null,
    depth: Dp = 3.dp,
    shadowElevation: Dp = 8.dp,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalDevThemeExtras.current.isDark
    val borderBase = LocalDevThemeExtras.current.borderHairline
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressShift by animateDpAsState(
        targetValue = if (onClick != null && enabled && isPressed) 1.5.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_obsidian"
    )
    val dynamicElevation by animateDpAsState(
        targetValue = if (isPressed) (shadowElevation * 0.35f) else shadowElevation,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "elev_obsidian"
    )

    val topBevelColor = remember(accentRimColor, borderBase, isDark) {
        accentRimColor ?: if (isDark) lerp(borderBase, Color.White, 0.24f).copy(alpha = 0.78f)
        else borderBase.copy(alpha = 0.9f)
    }
    val bottomBevelColor = remember(accentRimColor, borderBase, isDark) {
        if (accentRimColor != null) accentRimColor.copy(alpha = 0.38f)
        else if (isDark) Color.Black.copy(alpha = 0.7f)
        else borderBase.copy(alpha = 0.5f)
    }
    val surfaceBrush = remember(containerColor, isPressed, isDark) {
        val base = if (onClick != null && enabled && isPressed) {
            lerp(containerColor, if (isDark) Color.White else Color.Black, 0.05f)
        } else {
            containerColor
        }
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    lerp(base, Color.White, 0.045f),
                    base,
                    lerp(base, Color.Black, 0.14f)
                )
            )
        } else {
            Brush.verticalGradient(colors = listOf(base, base))
        }
    }

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true),
            enabled = enabled,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier.padding(bottom = if (shadowElevation > 0.dp) depth.coerceAtMost(3.dp) * 0.5f else 0.dp),
        propagateMinConstraints = true
    ) {
        Box(
            contentAlignment = contentAlignment,
            modifier = Modifier
                .offset(y = pressShift)
                .shadow(
                    elevation = dynamicElevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.72f else 0.14f),
                    spotColor = (accentRimColor ?: Color.Black).copy(alpha = if (isDark) 0.55f else 0.18f),
                    clip = false
                )
                .clip(shape)
                .background(surfaceBrush)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(topBevelColor, bottomBevelColor)),
                    shape = shape
                )
                .drawWithContent {
                    drawContent()
                    if (isDark) {
                        // Razor-thin specular obsidian glass highlight along the top edge
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.10f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(size.width * 0.10f, 1.dp.toPx()),
                            end = Offset(size.width * 0.90f, 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
                .then(clickableMod),
            content = content
        )
    }
}

@Composable
fun InsetWell25D(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    containerColor: Color = LocalDevThemeExtras.current.surfaceDim,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalDevThemeExtras.current.isDark
    val borderBase = LocalDevThemeExtras.current.borderHairline
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color.Black.copy(alpha = 0.85f), borderBase.copy(alpha = 0.65f))
                    } else {
                        listOf(borderBase.copy(alpha = 0.75f), borderBase.copy(alpha = 0.4f))
                    }
                ),
                shape = shape
            ),
        content = content
    )
}
