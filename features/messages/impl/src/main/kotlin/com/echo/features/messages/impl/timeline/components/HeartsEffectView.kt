/*
 * Copyright (c) 2026 Element Creations Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.features.messages.impl.timeline.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.echo.features.messages.impl.timeline.ActiveChatEffect
import com.echo.libraries.designsystem.preview.ElementPreview
import com.echo.libraries.designsystem.preview.PreviewsDayNight
import com.echo.libraries.matrix.api.core.UniqueId
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val HEARTS_PARTICLE_COUNT = 120
private const val HEARTS_GRAVITY = 3.2f
private const val HEARTS_MAX_DRIFT = 5f
private const val HEARTS_MAX_ROTATION = 5f
private const val HEARTS_KEY_FRAME_INTERVAL_MS = 15f
private const val HEARTS_DESIGN_SIZE = 500f
private const val HEARTS_CENTER_X = 248f
private const val HEARTS_CENTER_Y = 215f
private const val HEARTS_REMOVE_MARGIN = -100f
private const val HEARTS_SPRITE_SIZE = 256

private val TWO_PI = (PI * 2).toFloat()
private val RADIANS_TO_DEGREES = (180.0 / PI).toFloat()
private val HEARTS_SPRITE_SCALE = HEARTS_SPRITE_SIZE / HEARTS_DESIGN_SIZE

private val HEART_COLORS = intArrayOf(
    0xFFC2D2E0.toInt(),
    0xFFEBD6DB.toInt(),
    0xFFFFD32D.toInt(),
    0xFFFFBEAE.toInt(),
    0xFFFFADE2.toInt(),
    0xFFF272AB.toInt(),
    0xFFE43774.toInt(),
    0xFFFF5682.toInt(),
    0xFFF42439.toInt(),
    0xFFF77E9D.toInt(),
    0xFFF38E8C.toInt(),
    0xFFFC74B7.toInt(),
)

/**
 * Plays the active chat effect (hearts) over the room screen and reports completion
 * via [onFinish] so the presenter can clear it.
 *
 * Port of the web client's canvas hearts effect: hearts spawn below the viewport,
 * float upwards with a sinusoidal horizontal drift and tilt, and are removed once
 * they pass above the screen. The animation runs in the draw phase so each frame
 * only invalidates drawing rather than recomposing the room UI.
 */
@Composable
fun HeartsEffectView(
    effect: ActiveChatEffect?,
    onFinish: (UniqueId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentEffect = effect ?: return
    val onFinishRef = rememberUpdatedState(onFinish)
    val particles = remember(currentEffect.instanceId) { HeartParticleSystem() }
    val elapsedMs = remember(currentEffect.instanceId) { mutableFloatStateOf(0f) }
    LaunchedEffect(currentEffect.instanceId) {
        var startNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            if (startNanos == 0L) {
                startNanos = frameNanos
            }
            val elapsed = (frameNanos - startNanos) / 1_000_000f
            elapsedMs.floatValue = elapsed
            if (particles.isReady && elapsed >= particles.durationMs) {
                break
            }
        }
        onFinishRef.value(currentEffect.instanceId)
    }
    Canvas(modifier = modifier) {
        val canvasDensity = density
        particles.initialize(
            width = size.width / canvasDensity,
            height = size.height / canvasDensity,
        )
        val canvas = drawContext.canvas.nativeCanvas
        canvas.save()
        canvas.scale(canvasDensity, canvasDensity)
        particles.draw(canvas, elapsedMs.floatValue)
        canvas.restore()
    }
}

private data class HeartParticle(
    val xColumn: Float,
    val startY: Float,
    val scale: Float,
    val maximumDrift: Float,
    val maximumRotation: Float,
    val gravity: Float,
    val spriteIndex: Int,
) {
    val removalTimeMs: Float =
        ((startY - HEARTS_REMOVE_MARGIN) / gravity) * HEARTS_KEY_FRAME_INTERVAL_MS
}

private class HeartParticleSystem {
    private var particles: List<HeartParticle>? = null

    var durationMs: Float = 0f
        private set

    val isReady: Boolean
        get() = particles != null

    fun initialize(width: Float, height: Float) {
        if (particles != null || width <= 0f || height <= 0f) return
        val random = Random.Default
        val newParticles = List(HEARTS_PARTICLE_COUNT) {
            val x = random.nextFloat() * width
            val y = random.nextFloat() * height + height
            HeartParticle(
                xColumn = x,
                startY = y,
                scale = random.nextFloat() * 0.07f + 0.04f,
                maximumDrift = random.nextFloat() * HEARTS_MAX_DRIFT + 3.5f,
                maximumRotation = random.nextFloat() * HEARTS_MAX_ROTATION + 3.5f,
                gravity = HEARTS_GRAVITY + random.nextFloat() * 4.8f,
                spriteIndex = random.nextInt(HEART_COLORS.size),
            )
        }
        particles = newParticles
        durationMs = newParticles.maxOf { it.removalTimeMs }
    }

    fun draw(canvas: AndroidCanvas, elapsedMs: Float) {
        val particles = particles ?: return
        val ticks = elapsedMs / HEARTS_KEY_FRAME_INTERVAL_MS
        for (particle in particles) {
            val y = particle.startY - particle.gravity * ticks
            if (y < HEARTS_REMOVE_MARGIN) continue
            val peakDistance = 75f * particle.maximumDrift
            val angularFrequency = (TWO_PI / peakDistance).toDouble()
            val drift = sin(0.7 * angularFrequency * y).toFloat()
            val x = particle.xColumn + 6f * particle.maximumDrift * drift
            val tilt = sin(angularFrequency * y * 0.8).toFloat()
            val rotationDegrees = 0.1f * particle.maximumRotation * tilt * RADIANS_TO_DEGREES
            canvas.save()
            canvas.translate(x, y)
            canvas.scale(particle.scale, particle.scale)
            canvas.translate(HEARTS_CENTER_X, HEARTS_CENTER_Y)
            canvas.rotate(rotationDegrees)
            canvas.translate(-HEARTS_CENTER_X, -HEARTS_CENTER_Y)
            canvas.drawBitmap(
                HeartSprites.bitmaps[particle.spriteIndex],
                null,
                HeartSprites.heartRect,
                HeartSprites.paint,
            )
            canvas.restore()
        }
    }
}

private object HeartSprites {
    val heartRect = RectF(0f, 0f, HEARTS_DESIGN_SIZE, HEARTS_DESIGN_SIZE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
    }
    val bitmaps: List<Bitmap> by lazy {
        HEART_COLORS.map { color ->
            Bitmap.createBitmap(
                HEARTS_SPRITE_SIZE,
                HEARTS_SPRITE_SIZE,
                Bitmap.Config.ARGB_8888,
            ).also { bitmap ->
                val canvas = AndroidCanvas(bitmap)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    style = Paint.Style.FILL
                }
                canvas.drawPath(heartPath(), fillPaint)
            }
        }
    }

    private fun heartPath(): Path = Path().apply {
        val s = HEARTS_SPRITE_SCALE
        moveTo(140f * s, 20f * s)
        cubicTo(73f * s, 20f * s, 20f * s, 74f * s, 20f * s, 140f * s)
        cubicTo(20f * s, 275f * s, 156f * s, 310f * s, 248f * s, 443f * s)
        cubicTo(336f * s, 311f * s, 477f * s, 270f * s, 477f * s, 140f * s)
        cubicTo(477f * s, 74f * s, 423f * s, 20f * s, 357f * s, 20f * s)
        cubicTo(309f * s, 20f * s, 267f * s, 48f * s, 248f * s, 89f * s)
        cubicTo(229f * s, 48f * s, 188f * s, 20f * s, 140f * s, 20f * s)
        close()
    }
}

@PreviewsDayNight
@Composable
internal fun HeartsEffectCanvasPreview() {
    ElementPreview {
        val particles = remember { HeartParticleSystem() }
        Canvas(modifier = Modifier.size(360.dp, 640.dp)) {
            val canvasDensity = density
            particles.initialize(
                width = size.width / canvasDensity,
                height = size.height / canvasDensity,
            )
            val canvas = drawContext.canvas.nativeCanvas
            canvas.save()
            canvas.scale(canvasDensity, canvasDensity)
            particles.draw(canvas, elapsedMs = 1_500f)
            canvas.restore()
        }
    }
}
