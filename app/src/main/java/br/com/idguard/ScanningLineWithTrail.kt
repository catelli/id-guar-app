package br.com.idguard

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

@Composable
fun ScanningLineWithTrail(
    modifier: Modifier = Modifier,
    speedMs: Int = 2200,
    lineThickness: Float = 3f,        // dp
    trailCount: Int = 14,
    trailGap: Float = 5f,             // dp entre trilhas
    maxAlpha: Float = 0.9f,           // opacidade da linha
    minTrailAlpha: Float = 0.04f,     // opacidade mínima do rastro
    trailDecay: Float = 0.22f,        // quão rápido o rastro some (exp)
    color: Color = Color(0xFF10B981)
) {
    val density = LocalDensity.current
    val infinite = rememberInfiniteTransition(label = "scan")

    // easing senoidal (suave nas viradas)
    val easeInOutSine = Easing { t ->
        ((1f - cos(Math.PI.toFloat() * t)) / 2f)
    }

    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(speedMs, easing = easeInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "progress"
    )

    // direção do movimento (pra “empurrar” o rastro pro lado certo)
    var prev by remember { mutableFloatStateOf(0f) }
    val direction = remember(t) { if (t >= prev) 1f else -1f }.also { prev = t }

    Canvas(
        modifier = modifier.fillMaxWidth()
    ) {
        val w = size.width
        val h = size.height
        val linePx = with(density) { lineThickness.dp.toPx() }
        val gapPx = with(density) { trailGap.dp.toPx() }
        val horizontalMargin = with(density) { 1.dp.toPx() }
        val usableWidth = w - 2 * horizontalMargin

        val y = (t * (h - linePx)).coerceIn(0f, h - linePx)

        val edgeFade = sin(Math.PI.toFloat() * t)   // 0 nas bordas, 1 no meio
        val edgeAlphaFactor = edgeFade.pow(0.7f)                 // curva mais “cheia” no meio

        val pulse = 0.85f + 0.15f * sin(2f * Math.PI.toFloat() * t)
        val baseAlpha = (maxAlpha * pulse * edgeAlphaFactor).coerceIn(0f, 1f)

        val lineBrush = Brush.horizontalGradient(
            0f to Color.Transparent,
            0.5f to color,
            1f to Color.Transparent
        )
        val glowHeight = (linePx * 4f).coerceAtMost(h * 0.15f)

        drawRect(
            brush = lineBrush,
            topLeft = Offset(horizontalMargin, y),
            size = Size(usableWidth, linePx),
            alpha = baseAlpha
        )

        for (i in 1..trailCount) {
            val yy = (y - direction * i * gapPx).coerceIn(0f, h - linePx)

            val decay = exp(-trailDecay * i)
            val trailAlpha = (maxAlpha * decay * edgeAlphaFactor)
                .coerceAtLeast(minTrailAlpha)
                .coerceAtMost(maxAlpha * 0.8f)

            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to color.copy(alpha = trailAlpha * 0.55f),
                    1f to Color.Transparent
                ),
                topLeft = Offset(horizontalMargin, (yy - glowHeight / 2f).coerceIn(0f, h - glowHeight)),
                size = Size(usableWidth, glowHeight)
            )

            drawRect(
                brush = lineBrush,
                topLeft = Offset(horizontalMargin, yy),
                size = Size(usableWidth, linePx),
                alpha = trailAlpha
            )
        }
    }
}
