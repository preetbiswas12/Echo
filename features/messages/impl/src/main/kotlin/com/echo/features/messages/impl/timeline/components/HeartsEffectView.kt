/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.timeline.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.echo.features.messages.impl.timeline.ActiveChatEffect
import com.echo.libraries.designsystem.preview.ElementPreview
import com.echo.libraries.designsystem.preview.PreviewsDayNight
import com.echo.libraries.matrix.api.core.UniqueId
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val HEARTS_PARTICLE_COUNT = 120
private const val HEARTS_ANIMATION_DURATION_MS = 3000
private const val HEART_MAX_ROTATION_DEGREES = 24f

private val HEART_COLORS = listOf(
    Color(0xFFFF4D6D),
    Color(0xFFFF758F),
    Color(0xFFFF8FA3),
    Color(0xFFC9184A),
    Color(0xFFE5383B),
)

/**
 * Plays the active chat effect (hearts) over the room screen and reports completion
 * via [onFinish] so the presenter can clear it.
 */
@Composable
fun HeartsEffectView(
    effect: ActiveChatEffect?,
    onFinish: (UniqueId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentEffect = effect ?: return
    val onFinishRef = rememberUpdatedState(onFinish)
    var progress by remember(currentEffect.instanceId) { mutableFloatStateOf(0f) }
    LaunchedEffect(currentEffect.instanceId) {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(durationMillis = HEARTS_ANIMATION_DURATION_MS, easing = LinearEasing),
        ) { value, _ -> progress = value }
        onFinishRef.value(currentEffect.instanceId)
    }
    HeartsEffectCanvas(progress = progress, modifier = modifier)
}

@Composable
internal fun HeartsEffectCanvas(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val particles = remember { createHeartParticles() }
    val heartPath = remember { createHeartPath() }
    Canvas(modifier = modifier) {
        particles.forEach { particle ->
            drawHeart(particle = particle, heartPath = heartPath, progress = progress)
        }
    }
}

private data class HeartParticle(
    val startXFraction: Float,
    val swayAmplitude: Float,
    val swayFrequency: Float,
    val swayPhase: Float,
    val sizeFraction: Float,
    val delay: Float,
    val color: Color,
)

private fun createHeartParticles(): List<HeartParticle> {
    val random = Random(42)
    return List(HEARTS_PARTICLE_COUNT) {
        HeartParticle(
            startXFraction = random.nextFloat(),
            swayAmplitude = 0.01f + random.nextFloat() * 0.04f,
            swayFrequency = 2f + random.nextFloat() * 3f,
            swayPhase = random.nextFloat() * (2f * PI.toFloat()),
            sizeFraction = 0.035f + random.nextFloat() * 0.055f,
            delay = random.nextFloat() * 0.4f,
            color = HEART_COLORS[random.nextInt(HEART_COLORS.size)],
        )
    }
}

private fun createHeartPath(): Path = Path().apply {
    moveTo(0f, -0.12f)
    cubicTo(0.18f, -0.38f, 0.5f, -0.32f, 0.5f, -0.05f)
    cubicTo(0.5f, 0.18f, 0.28f, 0.34f, 0f, 0.5f)
    cubicTo(-0.28f, 0.34f, -0.5f, 0.18f, -0.5f, -0.05f)
    cubicTo(-0.5f, -0.32f, -0.18f, -0.38f, 0f, -0.12f)
    close()
}

private fun DrawScope.drawHeart(particle: HeartParticle, heartPath: Path, progress: Float) {
    val localProgress = ((progress - particle.delay) / (1f - particle.delay)).coerceIn(0f, 1f)
    val alpha = sin(PI * localProgress).toFloat()
    if (alpha <= 0f) return
    val sway = sin(particle.swayPhase + localProgress * particle.swayFrequency * 2 * PI).toFloat()
    val x = (particle.startXFraction + sway * particle.swayAmplitude) * size.width
    val y = (-0.15f + localProgress * 1.35f) * size.height
    val heartSize = particle.sizeFraction * min(size.width, size.height)
    withTransform({
        translate(x, y)
        rotate(sway * HEART_MAX_ROTATION_DEGREES, pivot = Offset.Zero)
        scale(heartSize, heartSize, pivot = Offset.Zero)
    }) {
        drawPath(path = heartPath, color = particle.color.copy(alpha = alpha))
    }
}

@PreviewsDayNight
@Composable
internal fun HeartsEffectCanvasPreview() {
    ElementPreview {
        HeartsEffectCanvas(progress = 0.45f, modifier = Modifier.size(360.dp, 640.dp))
    }
}
