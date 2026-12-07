package com.example.sample.security.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Short verification beat after a correct vault PIN.
 * Circle + check draw (same vibe as common Lottie verify marks), then unlock.
 */
@Composable
fun PinSuccessScreen(
    onFinished: () -> Unit,
) {
    val ring = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    val scale = remember { Animatable(0.55f) }
    val pulse = remember { Animatable(0f) }
    val label = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        }
        launch {
            ring.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            delay(220)
            check.animateTo(1f, tween(420, easing = LinearOutSlowInEasing))
        }
        launch {
            delay(280)
            pulse.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            delay(380)
            label.animateTo(1f, tween(280))
        }
        delay(1250)
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF7FBFF)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(168.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = size.minDimension * 0.065f
                    val pad = size.minDimension * 0.08f
                    val diameter = size.minDimension - pad * 2f
                    val topLeft = Offset(pad, pad)

                    // Soft expanding halo (verification pulse).
                    if (pulse.value > 0f) {
                        val halo = diameter * (1f + 0.35f * pulse.value)
                        drawCircle(
                            color = Color(0xFF1D4ED8).copy(alpha = (1f - pulse.value) * 0.28f),
                            radius = halo / 2f,
                            center = center,
                        )
                    }

                    // Filled badge.
                    drawCircle(
                        color = Color(0xFF1D4ED8),
                        radius = diameter / 2f,
                        center = center,
                    )

                    // Outer ring draw-on.
                    drawArc(
                        color = Color(0xFF93C5FD),
                        startAngle = -90f,
                        sweepAngle = 360f * ring.value,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )

                    // Check mark path progress.
                    val progress = check.value
                    if (progress > 0f) {
                        val left = Offset(center.x - diameter * 0.22f, center.y + diameter * 0.02f)
                        val mid = Offset(center.x - diameter * 0.05f, center.y + diameter * 0.18f)
                        val right = Offset(center.x + diameter * 0.26f, center.y - diameter * 0.18f)
                        val firstLeg = 0.38f
                        val checkStroke = Stroke(width = stroke * 1.15f, cap = StrokeCap.Round)

                        if (progress <= firstLeg) {
                            val t = progress / firstLeg
                            drawLine(
                                color = Color.White,
                                start = left,
                                end = Offset(
                                    left.x + (mid.x - left.x) * t,
                                    left.y + (mid.y - left.y) * t,
                                ),
                                strokeWidth = checkStroke.width,
                                cap = StrokeCap.Round,
                            )
                        } else {
                            drawLine(
                                color = Color.White,
                                start = left,
                                end = mid,
                                strokeWidth = checkStroke.width,
                                cap = StrokeCap.Round,
                            )
                            val t = ((progress - firstLeg) / (1f - firstLeg)).coerceIn(0f, 1f)
                            drawLine(
                                color = Color.White,
                                start = mid,
                                end = Offset(
                                    mid.x + (right.x - mid.x) * t,
                                    mid.y + (right.y - mid.y) * t,
                                ),
                                strokeWidth = checkStroke.width,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "Verified",
                color = VaultNavy.copy(alpha = label.value),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Unlocking vault…",
                color = VaultSecondary.copy(alpha = label.value),
                fontSize = 14.sp,
            )
        }
    }
}
