package com.dhruvathaide.gridly.ui.design

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

private const val SHRINK_STEP = 0.9f
private const val SMALLEST_SCALE = 0.6f

/** Text that gets smaller, rather than splitting a word or cutting it off, when its space is narrow. */
@Composable
fun FitText(text: String, style: TextStyle, color: Color, textAlign: TextAlign, maxLines: Int, modifier: Modifier) {
    var scale: Float by remember(text, style) { mutableFloatStateOf(1f) }
    Text(
        text = text,
        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
        color = color,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
        onTextLayout = { layout ->
            if (scale > SMALLEST_SCALE && layout.doesNotFit(text)) scale *= SHRINK_STEP
        }
    )
}

private fun TextLayoutResult.doesNotFit(text: String): Boolean {
    val last: Int = lineCount - 1
    val splitsWord: Boolean = (0 until last).any { line ->
        val end: Int = getLineEnd(line)
        end in 1 until text.length && !text[end - 1].isWhitespace() && !text[end].isWhitespace()
    }
    return splitsWord || hasVisualOverflow || isLineEllipsized(last)
}
