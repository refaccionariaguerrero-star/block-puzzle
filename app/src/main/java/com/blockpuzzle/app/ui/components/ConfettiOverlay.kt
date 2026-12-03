package com.blockpuzzle.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiPiece(
    val xFraction: Float,
    val startY: Float,
    val speed: Float,
    val width: Float,
    val height: Float,
    val color: Color,
    val swayPhase: Float,
    val rotationSpeed: Float
)

/**
 * Animación ligera de confeti en colores pastel al completar el tablero.
 */
@Composable
fun ConfettiOverlay(modifier: Modifier = Modifier) {
    val colors = remember {
        listOf(
            Color(0xFFF4B8B8),
            Color(0xFFB8B5E8),
            Color(0xFFAEE1E1),
            Color(0xFFBCD7EE),
            Color(0xFFF7DD95),
            Color(0xFF6366F1)
        )
    }

    val pieces = remember {
        val rng = Random(42)
        List(52) {
            ConfettiPiece(
                xFraction = rng.nextFloat(),
                startY = -rng.nextFloat() * 0.8f,
                speed = 0.65f + rng.nextFloat() * 0.7f,
                width = 10f + rng.nextFloat() * 10f,
                height = 6f + rng.nextFloat() * 7f,
                color = colors[it % colors.size],
                swayPhase = rng.nextFloat() * 6.28f,
                rotationSpeed = 120f + rng.nextFloat() * 240f
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "confetti")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confetti_progress"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val yFrac = ((p.startY + progress * p.speed * 1.6f) % 1.25f)
            val x = size.width * p.xFraction + sin(progress * 6.28f + p.swayPhase) * 24f
            val y = size.height * yFrac
            rotate(degrees = progress * p.rotationSpeed, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color,
                    topLeft = Offset(x - p.width / 2f, y - p.height / 2f),
                    size = Size(p.width, p.height)
                )
            }
        }
    }
}

