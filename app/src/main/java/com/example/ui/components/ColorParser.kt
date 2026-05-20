package com.example.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.LocalTextStyle

fun parseColoredText(input: String): AnnotatedString {
    return buildAnnotatedString {
        val regex = Regex("<#([A-Fa-f0-9]{6})>")
        var lastEnd = 0
        var currentColor: Color? = null
        
        val matches = regex.findAll(input).toList()
        
        for (match in matches) {
            // Text before this tag
            if (match.range.first > lastEnd) {
                val text = input.substring(lastEnd, match.range.first)
                if (currentColor != null) {
                    withStyle(style = SpanStyle(color = currentColor)) { append(text) }
                } else {
                    append(text)
                }
            }
            // Update color
            try {
                val hex = match.groupValues[1]
                currentColor = Color(android.graphics.Color.parseColor("#$hex"))
            } catch (e: Exception) {
                // Ignore invalid
            }
            lastEnd = match.range.last + 1
        }
        
        // Append remaining text
        if (lastEnd < input.length) {
            val text = input.substring(lastEnd)
            if (currentColor != null) {
                withStyle(style = SpanStyle(color = currentColor)) { append(text) }
            } else {
                append(text)
            }
        }
    }
}

@Composable
fun AnswerText(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    color: Color = Color.Unspecified
) {
    Text(
        text = parseColoredText(text),
        modifier = modifier,
        fontSize = fontSize,
        fontWeight = fontWeight,
        style = LocalTextStyle.current,
        textAlign = textAlign,
        color = color
    )
}

