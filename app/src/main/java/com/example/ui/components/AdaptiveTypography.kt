package com.example.ui.components

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * Responsive screen geometry & spacing metrics derived from available width so
 * frames, paddings, and text scale cleanly across narrow phones, standard phones,
 * foldables, and tablets without crowding or awkward line breaks.
 */
@Immutable
data class AdaptiveLayoutMetrics(
    val horizontalPadding: Dp = 16.dp,
    val cardPadding: Dp = 16.dp,
    val itemSpacing: Dp = 14.dp,
    val compactSpacing: Dp = 10.dp,
    val textScale: Float = 1f,
    val isCompactWidth: Boolean = false,
)

fun computeAdaptiveLayoutMetrics(availableWidth: Dp): AdaptiveLayoutMetrics = when {
    availableWidth < 360.dp -> AdaptiveLayoutMetrics(
        horizontalPadding = 12.dp,
        cardPadding = 12.dp,
        itemSpacing = 12.dp,
        compactSpacing = 8.dp,
        textScale = 0.90f,
        isCompactWidth = true,
    )
    availableWidth < 420.dp -> AdaptiveLayoutMetrics(
        horizontalPadding = 14.dp,
        cardPadding = 14.dp,
        itemSpacing = 14.dp,
        compactSpacing = 9.dp,
        textScale = 0.96f,
        isCompactWidth = false,
    )
    availableWidth < 600.dp -> AdaptiveLayoutMetrics(
        horizontalPadding = 16.dp,
        cardPadding = 16.dp,
        itemSpacing = 16.dp,
        compactSpacing = 10.dp,
        textScale = 1.0f,
        isCompactWidth = false,
    )
    else -> AdaptiveLayoutMetrics(
        horizontalPadding = 22.dp,
        cardPadding = 18.dp,
        itemSpacing = 16.dp,
        compactSpacing = 12.dp,
        textScale = 1.04f,
        isCompactWidth = false,
    )
}

val LocalAdaptiveLayout = compositionLocalOf { AdaptiveLayoutMetrics() }

/**
 * Auto-scaling Text composable that smoothly shrinks font size down to [minFontSize]
 * whenever the label would overflow or wrap awkwardly, keeping buttons, pills, KPIs,
 * headers, and navigation items crisp and balanced on every screen width & font scale.
 */
@Composable
fun AutoFitText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = 1,
    minFontSize: TextUnit = 9.5.sp,
) {
    val adaptive = LocalAdaptiveLayout.current
    val baseFontSizeSp = remember(style.fontSize, adaptive.textScale) {
        val raw = if (style.fontSize.isSpecified) style.fontSize.value else 14f
        (raw * adaptive.textScale).coerceAtLeast(minFontSize.value)
    }
    val minSp = minFontSize.value.coerceAtMost(baseFontSizeSp)

    var currentSizeSp by remember(text, baseFontSizeSp, maxLines) {
        mutableFloatStateOf(baseFontSizeSp)
    }
    var readyToDraw by remember(text, baseFontSizeSp, maxLines) {
        mutableStateOf(false)
    }

    val resolvedColor = if (color != Color.Unspecified) color else LocalContentColor.current
    val mergedStyle = remember(style, currentSizeSp, fontWeight, fontFamily) {
        style.copy(
            fontSize = currentSizeSp.sp,
            lineHeight = (currentSizeSp * 1.28f).sp,
            fontWeight = fontWeight ?: style.fontWeight,
            fontFamily = fontFamily ?: style.fontFamily,
        )
    }

    Text(
        text = text,
        color = resolvedColor,
        style = mergedStyle,
        textAlign = textAlign,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result ->
            val overflowed = result.didOverflowWidth || result.didOverflowHeight || result.hasVisualOverflow
            if (overflowed && currentSizeSp > minSp) {
                val next = (currentSizeSp * 0.90f).coerceAtLeast(minSp)
                if (next < currentSizeSp - 0.1f) {
                    currentSizeSp = next
                } else {
                    readyToDraw = true
                }
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw) {
                drawContent()
            }
        }
    )
}
