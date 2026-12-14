package com.example.ui.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.ChatMessageEntity
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.LocalDevThemeExtras
import java.io.File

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
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        segments.forEach { segment ->
            when (segment) {
                is MarkdownSegment.TextBlock -> {
                    SelectionContainer {
                        FormattedProseBlock(
                            text = segment.text,
                            textColor = textColor
                        )
                    }
                }
                is MarkdownSegment.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, extras.borderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = segment.language.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { onCopyCode(segment.code) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy code",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            SelectionContainer {
                                Text(
                                    text = segment.code,
                                    fontFamily = extras.monoFont,
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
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
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 15.sp, color = primaryColor)) {
                            append(trimmed.removePrefix("### "))
                        }
                    }
                    trimmed.startsWith("## ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.5.sp, color = textColor)) {
                            append(trimmed.removePrefix("## "))
                        }
                    }
                    trimmed.startsWith("# ") -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, color = textColor)) {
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

    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyLarge,
        color = textColor
    )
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
        if (match.range.first > idx) {
            append(line.substring(idx, match.range.first))
        }
        val token = match.value
        if (token.startsWith("**") && token.endsWith("**")) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = textColor)) {
                append(token.removeSurrounding("**"))
            }
        } else if (token.startsWith("`") && token.endsWith("`")) {
            withStyle(
                SpanStyle(
                    fontFamily = monoFont,
                    fontSize = 13.sp,
                    color = primaryColor,
                    background = codeBg.copy(alpha = 0.7f)
                )
            ) {
                append(" ${token.removeSurrounding("`")} ")
            }
        }
        idx = match.range.last + 1
    }
    if (idx < line.length) {
        append(line.substring(idx))
    }
}

@Composable
fun ChatMessageBubble(
    message: ChatMessageEntity,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isUser = message.role == "user"
    val extras = LocalDevThemeExtras.current
    val radius = extras.animatedBubbleRadius
    val bubbleStyle = extras.spec.bubbleStyle
    val pad = extras.uiDensity.bubblePadding

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (isUser) {
            val containerColor = when (bubbleStyle) {
                ChatBubbleStyle.SOLID -> MaterialTheme.colorScheme.primary
                ChatBubbleStyle.GLASS -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ChatBubbleStyle.MINIMAL -> MaterialTheme.colorScheme.surfaceVariant
            }
            val contentColor = when (bubbleStyle) {
                ChatBubbleStyle.SOLID -> MaterialTheme.colorScheme.onPrimary
                ChatBubbleStyle.GLASS -> MaterialTheme.colorScheme.onBackground
                ChatBubbleStyle.MINIMAL -> MaterialTheme.colorScheme.onBackground
            }
            val border = when (bubbleStyle) {
                ChatBubbleStyle.GLASS -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ChatBubbleStyle.MINIMAL -> BorderStroke(1.dp, extras.borderHairline)
                ChatBubbleStyle.SOLID -> null
            }

            Surface(
                shape = RoundedCornerShape(
                    topStart = radius,
                    topEnd = radius,
                    bottomStart = radius,
                    bottomEnd = 6.dp
                ),
                color = containerColor,
                border = border,
                modifier = Modifier.widthIn(max = 315.dp)
            ) {
                Column(modifier = Modifier.padding(pad)) {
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
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor
                    )
                }
            }
        } else {
            val containerColor = when (bubbleStyle) {
                ChatBubbleStyle.GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                ChatBubbleStyle.SOLID -> MaterialTheme.colorScheme.surfaceVariant
                ChatBubbleStyle.MINIMAL -> Color.Transparent
            }
            val border = when (bubbleStyle) {
                ChatBubbleStyle.GLASS -> BorderStroke(1.dp, extras.borderHairline)
                ChatBubbleStyle.SOLID -> null
                ChatBubbleStyle.MINIMAL -> null
            }

            Column(modifier = Modifier.fillMaxWidth(0.96f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "DEV AI",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = if (message.usedFallbackModel) "DEV • Lite" else "DEV",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    IconButton(
                        onClick = { onCopy(message.content) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy response",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                if (bubbleStyle == ChatBubbleStyle.MINIMAL) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(24.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        RichMarkdownContent(
                            text = message.content,
                            textColor = MaterialTheme.colorScheme.onBackground,
                            onCopyCode = onCopy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 6.dp,
                            topEnd = radius,
                            bottomStart = radius,
                            bottomEnd = radius
                        ),
                        color = containerColor,
                        border = border,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RichMarkdownContent(
                            text = message.content,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            onCopyCode = onCopy,
                            modifier = Modifier.padding(pad)
                        )
                    }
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
    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "alpha"
    )

    Column(modifier = modifier.fillMaxWidth(0.96f)) {
        Surface(
            shape = RoundedCornerShape(extras.animatedBubbleRadius),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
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
                Row(
                    modifier = Modifier.padding(extras.uiDensity.bubblePadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(3) { i ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(if (i == 1) pulseAlpha else 1.25f - pulseAlpha * 0.6f)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            } else {
                Column(modifier = Modifier.padding(extras.uiDensity.bubblePadding)) {
                    RichMarkdownContent(
                        text = streamingText,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        onCopyCode = onCopyCode
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(7.dp)
                            .height(13.dp)
                            .alpha(pulseAlpha)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
                    )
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
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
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
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Text("Dismiss")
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
