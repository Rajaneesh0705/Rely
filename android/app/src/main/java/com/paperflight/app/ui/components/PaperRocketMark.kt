package com.paperflight.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.paperflight.app.ui.theme.LocalPaperPalette

/**
 * Minimal folded paper-rocket emblem drawn with crisp ink strokes and a warm fold fill.
 */
@Composable
fun PaperRocketMark(
    modifier: Modifier = Modifier,
    strokeColor: Color? = null,
    foldColor: Color? = null
) {
    val palette = LocalPaperPalette.current
    val ink = strokeColor ?: palette.inkPrimary
    val fold = foldColor ?: palette.accentRocket

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val outerWing = Path().apply {
            moveTo(w * 0.12f, h * 0.54f)
            lineTo(w * 0.88f, h * 0.16f)
            lineTo(w * 0.64f, h * 0.86f)
            lineTo(w * 0.44f, h * 0.63f)
            close()
        }

        val innerCrease = Path().apply {
            moveTo(w * 0.88f, h * 0.16f)
            lineTo(w * 0.44f, h * 0.63f)
            lineTo(w * 0.36f, h * 0.78f)
            lineTo(w * 0.38f, h * 0.59f)
            close()
        }

        drawPath(path = innerCrease, color = fold.copy(alpha = 0.28f))
        drawPath(
            path = outerWing,
            color = ink,
            style = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = innerCrease,
            color = fold,
            style = Stroke(width = w * 0.045f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
