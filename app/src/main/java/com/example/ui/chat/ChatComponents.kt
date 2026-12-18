package com.example.ui.chat

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.cloud.GroundingSource
import com.example.data.cloud.GroundingSourceCodec
import com.example.data.local.ChatMessageEntity
import com.example.ui.components.DevBrandEmblem
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.Surface25D
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

private sealed interface MarkdownSegment {
    data class TextBlock(val text: String) : MarkdownSegment
    data class CodeBlock(val language: String, val code: String) : MarkdownSegment
}

private fun parseMarkdownSegments(raw: String): List<MarkdownSegment> {
    val segments = mutableListOf<MarkdownSegment>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\n?([\\s\\S]*?)```")
    var cursor = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > cursor) {
            val prose = raw.substring(cursor, match.range.first).trim()
            if (prose.isNotEmpty()) segments.add(MarkdownSegment.TextBlock(prose))
        }
        val lang = match.groupValues[1].ifBlank { "code" }
        val code = match.groupValues[2].trimEnd()
        segments.add(MarkdownSegment.CodeBlock(lang, code))
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) segments.add(MarkdownSegment.TextBlock(tail))
    }
    if (segments.isEmpty() && raw.isNotBlank()) {
        segments.add(MarkdownSegment.TextBlock(raw))
    }
    return segments
}

@Composable
fun RichMarkdownContent(
    text: String,
    textColor: Color,
    onCopyCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalDevThemeExtras.current
    val segments = remember(text) { parseMarkdownSegments(text) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.TextBlock -> {
                    SelectionContainer {
                        FormattedProseBlock(text = segment.text, textColor = textColor)
                    }
                }
                is MarkdownSegment.CodeBlock -> {
                    val codeShape = RoundedCornerShape(14.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = if (extras.isDark) 8.dp else 2.dp,
                                shape = codeShape,
                                ambientColor = Color.Black.copy(alpha = 0.65f),
                                spotColor = Color.Black.copy(alpha = 0.75f)
                            )
                            .clip(codeShape)
                            .background(extras.surfaceDim)
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lerp(extras.borderHairline, Color.White, 0.16f).copy(alpha = 0.72f),
                                        extras.borderHairline.copy(alpha = 0.42f)
                                    )
                                ),
                                shape = codeShape
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = segment.language.lowercase(),
                                fontFamily = extras.monoFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(
                                onClick = { onCopyCode(segment.code) },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Copy code",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        SelectionContainer {
                            Text(
                                text = segment.code,
                                fontFamily = extras.monoFont,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormattedProseBlock(text: String, textColor: Color) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val extras = LocalDevThemeExtras.current

    val annotated = remember(text, textColor, primaryColor, codeBg) {
        buildAnnotatedString {
            val lines = text.lines()
            lines.forEachIndexed { index, rawLine ->
                val trimmed = rawLine.trimStart()
                when {
                    trimmed.startsWith("### ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp, color = primaryColor)) {
                            append(trimmed.removePrefix("### "))
                        }
                    }
                    trimmed.startsWith("## ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = textColor)) {
                            append(trimmed.removePrefix("## "))
                        }
                    }
                    trimmed.startsWith("# ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp, color = textColor)) {
                            append(trimmed.removePrefix("# "))
                        }
                    }
                    else -> {
                        val lineText = if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                            "• " + trimmed.drop(2)
                        } else {
                            rawLine
                        }
                        appendInlineFormatted(lineText, textColor, primaryColor, codeBg, extras.monoFont)
                    }
                }
                if (index < lines.lastIndex) append("\n")
            }
        }
    }

    Text(text = annotated, style = MaterialTheme.typography.bodyLarge, color = textColor)
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendInlineFormatted(
    line: String,
    textColor: Color,
    primaryColor: Color,
    codeBg: Color,
    monoFont: androidx.compose.ui.text.font.FontFamily
) {
    val tokenRegex = Regex("(\\*\\*[^*]+\\*\\*|`[^`]+`)")
    var idx = 0
    for (match in tokenRegex.findAll(line)) {
        if (match.range.first > idx) append(line.substring(idx, match.range.first))
        val token = match.value
        if (token.startsWith("**") && token.endsWith("**")) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = textColor)) {
                append(token.removeSurrounding("**"))
            }
        } else if (token.startsWith("`") && token.endsWith("`")) {
            withStyle(
                SpanStyle(
                    fontFamily = monoFont,
                    fontSize = 13.5.sp,
                    color = primaryColor,
                    background = codeBg.copy(alpha = 0.85f)
                )
            ) {
                append(" ${token.removeSurrounding("`")} ")
            }
        }
        idx = match.range.last + 1
    }
    if (idx < line.length) append(line.substring(idx))
}

@Composable
fun ChatMessageBubble(
    message: ChatMessageEntity,
    onCopy: (String) -> Unit,
    isHighlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == "user"
    val extras = LocalDevThemeExtras.current
    val bubbleStyle = extras.spec.bubbleStyle
    val groundingSources = remember(message.groundingSourcesJson) {
        GroundingSourceCodec.decode(message.groundingSourcesJson)
    }

    // Smooth 2.5D spring arrival physics per message
    val entryProgress = remember(message.id) { Animatable(0f) }
    LaunchedEffect(message.id) {
        entryProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }
    val highlightLift by animateDpAsState(
        targetValue = if (isHighlighted) (-3).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "msg_highlight_lift"
    )
    val cardElevation by animateDpAsState(
        targetValue = when {
            isHighlighted -> 16.dp
            isUser -> 10.dp
            else -> 8.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "msg_25d_elevation"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = highlightLift)
            .graphicsLayer {
                val p = entryProgress.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 24f
                val s = 0.965f + (0.035f * p)
                scaleX = s
                scaleY = s
            },
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            val userBg = when (bubbleStyle) {
                ChatBubbleStyle.SOLID -> MaterialTheme.colorScheme.primary
                ChatBubbleStyle.GLASS, ChatBubbleStyle.MINIMAL -> MaterialTheme.colorScheme.surfaceVariant
            }
            val userFg = when (bubbleStyle) {
                ChatBubbleStyle.SOLID -> MaterialTheme.colorScheme.onPrimary
                ChatBubbleStyle.GLASS, ChatBubbleStyle.MINIMAL -> MaterialTheme.colorScheme.onSurface
            }
            val bubbleShape = RoundedCornerShape(
                topStart = 22.dp,
                topEnd = 22.dp,
                bottomStart = 22.dp,
                bottomEnd = 6.dp
            )

            Surface25D(
                shape = bubbleShape,
                containerColor = userBg,
                accentRimColor = if (isHighlighted) MaterialTheme.colorScheme.primary else null,
                depth = 3.dp,
                shadowElevation = cardElevation,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    if (!message.imageUri.isNullOrBlank()) {
                        val file = remember(message.imageUri) { File(message.imageUri) }
                        if (file.exists()) {
                            AsyncImage(
                                model = file,
                                contentDescription = "Attached photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    if (!message.attachmentName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, extras.borderHairline)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Description,
                                    contentDescription = "Attached document",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = message.attachmentName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = userFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = userFg
                    )
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    DevBrandEmblem(
                        size = 28.dp,
                        cornerRadius = 8.dp,
                        shadowElevation = 6.dp,
                        borderColor = extras.borderHairline.copy(alpha = 0.85f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        contentDescription = "Dev AI"
                    )
                    Text(
                        text = buildString {
                            append(if (message.usedFallbackModel) "Dev AI • Fast" else "Dev AI")
                            if (groundingSources.isNotEmpty()) append(" • Web")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { onCopy(message.content) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy response",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (bubbleStyle == ChatBubbleStyle.MINIMAL) {
                    Surface25D(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.72f else 0.94f),
                        accentRimColor = if (isHighlighted) MaterialTheme.colorScheme.primary else null,
                        depth = 2.dp,
                        shadowElevation = if (isHighlighted) cardElevation else 5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RichMarkdownContent(
                            text = message.content,
                            textColor = MaterialTheme.colorScheme.onBackground,
                            onCopyCode = onCopy,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp)
                        )
                    }
                } else {
                    Surface25D(
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.surface,
                        accentRimColor = if (isHighlighted) MaterialTheme.colorScheme.primary else null,
                        depth = 3.dp,
                        shadowElevation = cardElevation,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RichMarkdownContent(
                            text = message.content,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            onCopyCode = onCopy,
                            modifier = Modifier.padding(extras.uiDensity.bubblePadding)
                        )
                    }
                }

                if (groundingSources.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    GroundingSourcesRow(sources = groundingSources)
                }
            }
        }
    }
}

@Composable
private fun GroundingSourcesRow(sources: List<GroundingSource>) {
    val context = LocalContext.current
    val extras = LocalDevThemeExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        sources.forEachIndexed { idx, src ->
            Surface25D(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                    }
                },
                shape = RoundedCornerShape(50),
                containerColor = MaterialTheme.colorScheme.surface,
                depth = 2.dp,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("grounding_source_$idx")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = src.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 180.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StreamingAssistantBubble(
    streamingText: String?,
    onCopyCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalDevThemeExtras.current
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.tertiary
    val isStreamingTokens = !streamingText.isNullOrEmpty()

    // Smooth 2.5D spring elevation lift as stream activates
    val streamLift by animateDpAsState(
        targetValue = if (isStreamingTokens) (-2).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "stream_25d_lift"
    )
    val streamElevation by animateDpAsState(
        targetValue = if (isStreamingTokens) 16.dp else 10.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "stream_25d_elevation"
    )

    val entryProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entryProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    // Continuous harmonic glow pulses for typing indicator and avatar aura
    val glowTransition = rememberInfiniteTransition(label = "obsidian_glow_pulse")
    val auraPulse by glowTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )
    val wavePhase by glowTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_wave"
    )
    val caretPulse by glowTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "caret_pulse"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .offset(y = streamLift)
            .graphicsLayer {
                val p = entryProgress.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 20f
                val s = 0.97f + (0.03f * p)
                scaleX = s
                scaleY = s
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .drawBehind {
                        // Layered obsidian radial glow pulse around elephant emblem
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.42f * auraPulse),
                                    accent.copy(alpha = 0.16f * auraPulse),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension * (0.72f + 0.26f * auraPulse)
                            ),
                            radius = size.minDimension * (0.72f + 0.26f * auraPulse)
                        )
                    }
            ) {
                DevBrandEmblem(
                    size = 28.dp,
                    cornerRadius = 8.dp,
                    borderWidth = 1.2.dp,
                    borderColor = primary.copy(alpha = 0.45f + 0.45f * auraPulse),
                    contentDescription = "Dev AI thinking"
                )
            }
            Text(
                text = if (streamingText == null) "Thinking…" else "Dev AI • Live",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = lerp(MaterialTheme.colorScheme.onSurfaceVariant, primary, 0.55f + 0.45f * auraPulse)
            )
        }

        Surface25D(
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = if (extras.isDark) 0.88f else 0.96f),
            accentRimColor = primary.copy(alpha = 0.35f + 0.35f * auraPulse),
            depth = 3.dp,
            shadowElevation = streamElevation,
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
        ) {
            if (streamingText == null) {
                // Luminous 3-orb staggered typing indicator glow pulses
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    repeat(3) { index ->
                        val phaseOffset = index * 1.15f
                        val intensity = ((sin((wavePhase - phaseOffset).toDouble()) + 1.0) * 0.5).toFloat()
                        val orbColor = if (index == 2) lerp(primary, accent, 0.35f) else primary
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(18.dp)
                                .drawBehind {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                orbColor.copy(alpha = 0.55f * intensity),
                                                orbColor.copy(alpha = 0.12f * intensity),
                                                Color.Transparent
                                            ),
                                            center = center,
                                            radius = size.minDimension * (0.55f + 0.45f * intensity)
                                        ),
                                        radius = size.minDimension * (0.55f + 0.45f * intensity)
                                    )
                                }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((6.5f + 2.8f * intensity).dp)
                                    .alpha(0.40f + 0.60f * intensity)
                                    .clip(CircleShape)
                                    .background(orbColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Composing precise answer",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f + 0.35f * auraPulse)
                    )
                }
            } else {
                Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
                    RichMarkdownContent(
                        text = streamingText,
                        textColor = MaterialTheme.colorScheme.onBackground,
                        onCopyCode = onCopyCode
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .height(16.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            primary.copy(alpha = 0.55f * caretPulse),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                                        radius = size.maxDimension * 1.1f
                                    ),
                                    radius = size.maxDimension * 1.1f
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .width(6.dp)
                                .height(14.dp)
                                .alpha(caretPulse)
                                .background(primary, RoundedCornerShape(3.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ChatErrorBanner(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onSolveOffline: (() -> Unit)? = null
) {
    Surface25D(
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        accentRimColor = MaterialTheme.colorScheme.error.copy(alpha = 0.65f),
        depth = 2.dp,
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("chat_error_banner")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Error",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) { Text("Dismiss") }
                if (canRetry && onSolveOffline != null) {
                    TextButton(
                        onClick = onSolveOffline,
                        modifier = Modifier.testTag("chat_solve_offline_button"),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Solve Offline")
                    }
                }
                if (canRetry) {
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.testTag("chat_retry_button"),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }
        }
    }
}
