package com.ymport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.draw.alpha
import kotlin.math.roundToInt

/** Single-line text that auto-scrolls (marquee) when it does not fit its
 *  container, pauses at both ends, then loops. */
@Composable
fun MarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var containerWidth by remember { mutableIntStateOf(0) }
    var textWidth by remember(text) { mutableIntStateOf(0) }
    val scrolling = containerWidth > 0 && textWidth > containerWidth
    val offsetX = remember(text) { Animatable(0f) }
    LaunchedEffect(text, scrolling, textWidth, containerWidth) {
        if (!scrolling) {
            offsetX.snapTo(0f)
            return@LaunchedEffect
        }
        val distance = (textWidth - containerWidth).toFloat()
        val duration = (distance / 90f * 1000f).toInt().coerceIn(2500, 9000)
        while (true) {
            offsetX.snapTo(0f)
            delay(1400)
            offsetX.animateTo(-distance, tween(durationMillis = duration, easing = LinearEasing))
            delay(1400)
        }
    }
    Box(modifier = modifier.clip(RectangleShape).onSizeChanged { containerWidth = it.width }) {
        // Unbounded wrapper so the measured text width is the intrinsic
        // width even when it exceeds the clipped container (a plain Text
        // would report the constraint-clamped width and never scroll).
        Box(modifier = Modifier.wrapContentWidth(unbounded = true)) {
            Text(
                text = text,
                style = style,
                color = color,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) },
                onTextLayout = { layout -> textWidth = layout.size.width }
            )
        }
    }
}


/** The app's text field, in the Search box's language: a pill with a surface fill
 *  and a hairline border, no floating label or underline, an optional leading icon
 *  and a clear button when there is text to clear. Multi-line fields keep the same
 *  fill and border with a rounded-rectangle shape instead of a pill. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val shape = if (singleLine) CircleShape else RoundedCornerShape(12.dp)
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape),
        shape = shape,
        placeholder = placeholder?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailingIcon ?: if (!readOnly && value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear")
                }
            }
        } else {
            null
        },
        singleLine = singleLine,
        minLines = minLines,
        readOnly = readOnly,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            disabledContainerColor = MaterialTheme.colorScheme.surface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        )
    )
}


/** A section heading, the way Search heads its sections. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}


/** The app's card: a surface panel with a hairline border, as Search groups its
 *  results and empty states in. */
@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}
