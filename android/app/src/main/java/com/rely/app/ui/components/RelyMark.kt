package com.rely.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelyMotion
import kotlin.math.roundToInt

/**
 * Minimal folded paper-rocket emblem representing Rely.
 * When [onClick] is provided, renders with a >= 48dp touch target to return Home.
 * When [isFloating] is true, gently floats unless reduced motion is enabled.
 */
@Composable
fun RelyMark(
    modifier: Modifier = Modifier,
    strokeColor: Color? = null,
    foldColor: Color? = null,
    isFloating: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = LocalRelyPalette.current
    val reducedMotion = RelyMotion.isReducedMotion()
    val ink = strokeColor ?: palette.inkPrimary
    val fold = foldColor ?: palette.accentRocket

    val floatOffsetPx = if (isFloating && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "rocketFloat")
        val y by transition.animateFloat(
            initialValue = -4f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rocketFloatY"
        )
        y
    } else {
        0f
    }

    val drawCanvas: @Composable (Modifier) -> Unit = { canvasMod ->
        Canvas(
            modifier = canvasMod.offset { IntOffset(0, floatOffsetPx.roundToInt()) }
        ) {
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

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .relyPressFeedback(interactionSource)
                .clip(CircleShape)
                .semantics { contentDescription = "Return to Rely Home" }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            drawCanvas(modifier)
        }
    } else {
        drawCanvas(modifier)
    }
}
