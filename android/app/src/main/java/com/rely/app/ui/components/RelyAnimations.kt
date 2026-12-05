package com.rely.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.rely.app.ui.theme.LocalRelyPalette
import com.rely.app.ui.theme.RelyMotion
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

fun Modifier.relyPressFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true
): Modifier = composed {
    val reducedMotion = RelyMotion.isReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed && !reducedMotion) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun RelyStaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val reducedMotion = RelyMotion.isReducedMotion()
    var visible by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion && !visible) {
            delay((index.coerceIn(0, 6) * 35L))
            visible = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else RelyMotion.STANDARD_MS),
        label = "staggerAlpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else RelyMotion.STANDARD_MS,
            easing = FastOutSlowInEasing
        ),
        label = "staggerOffset"
    )

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offsetY
        }
    ) {
        content()
    }
}

@Composable
fun AnimatedCountText(
    targetValue: Int,
    suffix: String = "",
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight? = null,
    modifier: Modifier = Modifier
) {
    val reducedMotion = RelyMotion.isReducedMotion()
    val animated by animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 420),
        label = "countUp"
    )
    Text(
        text = "$animated$suffix",
        style = style,
        color = color,
        fontWeight = fontWeight,
        modifier = modifier
    )
}

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val radius: Float,
    val colorIndex: Int
)

/**
 * Lightweight Canvas overlay for Focus launch rocket trail and session/streak celebration.
 * Pre-allocates particles and respects system reduced motion.
 */
@Composable
fun RelyCelebrationOverlay(
    launchTrigger: Int,
    celebrateTrigger: Int,
    modifier: Modifier = Modifier
) {
    val reducedMotion = RelyMotion.isReducedMotion()
    if (reducedMotion) return

    val palette = LocalRelyPalette.current
    val launchProgress = remember { Animatable(0f) }
    val celebrateProgress = remember { Animatable(0f) }
    var showLaunch by remember { mutableStateOf(false) }
    var showCelebrate by remember { mutableStateOf(false) }

    val particles = remember {
        List(24) { idx ->
            val angle = (idx / 24f) * (2f * Math.PI.toFloat())
            val speed = 140f + (idx % 4) * 55f
            val radius = 5f + (idx % 3) * 2.5f
            ConfettiParticle(angle, speed, radius, idx % 5)
        }
    }
    val confettiColors = remember(palette) {
        listOf(
            palette.accentRocket,
            palette.accentSage,
            palette.streak,
            palette.warning,
            palette.accentCobalt
        )
    }

    LaunchedEffect(launchTrigger) {
        if (launchTrigger > 0) {
            showLaunch = true
            launchProgress.snapTo(0f)
            launchProgress.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
            showLaunch = false
        }
    }

    LaunchedEffect(celebrateTrigger) {
        if (celebrateTrigger > 0) {
            showCelebrate = true
            celebrateProgress.snapTo(0f)
            celebrateProgress.animateTo(1f, tween(1200, easing = FastOutSlowInEasing))
            showCelebrate = false
        }
    }

    if (!showLaunch && !showCelebrate) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        if (showLaunch) {
            val t = launchProgress.value
            val cx = w * 0.5f
            val cy = h * (0.82f - t * 0.72f)
            val alpha = (1f - (t - 0.75f).coerceAtLeast(0f) * 4f).coerceIn(0f, 1f)

            // Flame trail
            drawLine(
                brush = Brush.verticalGradient(
                    colors = palette.rocketFlameGradient.map { it.copy(alpha = alpha) },
                    startY = cy,
                    endY = cy + 96f
                ),
                start = Offset(cx, cy + 16f),
                end = Offset(cx, cy + 96f),
                strokeWidth = 10f,
                cap = StrokeCap.Round
            )

            // Paper rocket silhouette
            val rocketSize = 48f
            val wing = Path().apply {
                moveTo(cx, cy - rocketSize * 0.6f)
                lineTo(cx + rocketSize * 0.45f, cy + rocketSize * 0.4f)
                lineTo(cx, cy + rocketSize * 0.2f)
                lineTo(cx - rocketSize * 0.45f, cy + rocketSize * 0.4f)
                close()
            }
            drawPath(wing, color = palette.inkPrimary.copy(alpha = alpha))
            drawPath(
                wing,
                color = palette.accentRocket.copy(alpha = alpha),
                style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        if (showCelebrate) {
            val t = celebrateProgress.value
            val cx = w * 0.5f
            val cy = h * 0.36f
            val alpha = (1f - t).coerceIn(0f, 1f)

            particles.forEach { p ->
                val dist = p.speed * t * 2.2f
                val px = cx + cos(p.angleRad) * dist
                val py = cy + sin(p.angleRad) * dist + (t * t * 90f)
                drawCircle(
                    color = confettiColors[p.colorIndex].copy(alpha = alpha),
                    radius = p.radius * (1f - t * 0.3f),
                    center = Offset(px, py)
                )
            }
        }
    }
}
