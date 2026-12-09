package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.MatrixBlack
import kotlin.math.max
import kotlin.random.Random

private val MATRIX_CHARS = charArrayOf(
    '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
    'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J', 'K',
    'L', 'M', 'N', 'P', 'Q', 'R', 'S', 'T', 'U', 'V',
    'W', 'X', 'Y', 'Z', '$', '#', '@', '%', '&', '*', '+', '='
)

private class MatrixColumnState(
    var headY: Float,
    var speedPxPerSec: Float,
    var trailLength: Int,
    var isBrightColumn: Boolean,
    var charOffset: Int,
    var mutateTimer: Float
)

/**
 * Battery-conscious, lifecycle-aware Matrix Code Rain canvas.
 * Pauses automatically when the Activity/Lifecycle enters ON_PAUSE / background,
 * caps frame update cadence (~30 FPS) to minimize GPU/battery draw, and uses
 * pre-allocated column buffers to avoid GC pressure.
 */
@Composable
fun MatrixRainBackground(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    speedMultiplier: Float = 1.0f,
    brightness: Float = 0.85f,
    backgroundColor: Color = MatrixBlack
) {
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var tick by remember { mutableIntStateOf(0) }
    var isLifecycleActive by remember { mutableStateOf(true) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleActive = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleActive = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val density = LocalDensity.current
    val cellSizePx = remember(density) { with(density) { 18f * density.density.coerceIn(1f, 3.2f) / 1.5f } }
        .coerceIn(22f, 44f)

    val columns = remember(canvasSize.width, cellSizePx) {
        val count = if (canvasSize.width > 0) max(8, (canvasSize.width / cellSizePx).toInt()) else 0
        Array(count) { idx ->
            MatrixColumnState(
                headY = Random.nextFloat() * -1200f,
                speedPxPerSec = Random.nextFloat() * 190f + 110f,
                trailLength = Random.nextInt(8, 22),
                isBrightColumn = (idx % 3 == 0) || Random.nextFloat() < 0.35f,
                charOffset = Random.nextInt(MATRIX_CHARS.size),
                mutateTimer = Random.nextFloat() * 0.25f
            )
        }
    }

    val headPaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }
    val brightTrailPaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }
    val darkTrailPaint = remember {
        Paint().apply {
            isAntiAlias = true
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }
    }

    LaunchedEffect(enabled, isLifecycleActive, speedMultiplier, canvasSize, columns.size) {
        if (!enabled || !isLifecycleActive || columns.isEmpty() || canvasSize.height <= 0) return@LaunchedEffect
        var lastFrameNanos = 0L
        var accumulatorSec = 0f
        val targetStepSec = 1f / 32f // Smooth ~32fps cap for low battery consumption
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos == 0L) {
                    lastFrameNanos = frameNanos
                    return@withFrameNanos
                }
                val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                lastFrameNanos = frameNanos
                accumulatorSec += dt
                if (accumulatorSec >= targetStepSec) {
                    val step = accumulatorSec * speedMultiplier.coerceIn(0.3f, 2.5f)
                    accumulatorSec = 0f
                    val maxH = canvasSize.height.toFloat()
                    for (col in columns) {
                        col.headY += col.speedPxPerSec * step
                        col.mutateTimer += step
                        if (col.mutateTimer >= 0.14f) {
                            col.mutateTimer = 0f
                            col.charOffset = (col.charOffset + Random.nextInt(1, 5)) % MATRIX_CHARS.size
                        }
                        if (col.headY - col.trailLength * cellSizePx > maxH) {
                            col.headY = Random.nextFloat() * -320f - cellSizePx
                            col.speedPxPerSec = Random.nextFloat() * 200f + 100f
                            col.trailLength = Random.nextInt(8, 22)
                            col.isBrightColumn = Random.nextFloat() < 0.4f
                        }
                    }
                    tick++
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .onSizeChanged { canvasSize = it }
    ) {
        if (enabled && columns.isNotEmpty()) {
            val clampedBrightness = brightness.coerceIn(0.15f, 1.0f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Read tick to subscribe draw phase to animation updates without recomposition
                val framePulse = tick
                val textPx = cellSizePx * 0.82f
                headPaint.textSize = textPx
                brightTrailPaint.textSize = textPx
                darkTrailPaint.textSize = textPx

                val nativeCanvas = drawContext.canvas.nativeCanvas
                val maxHeight = size.height

                for (colIndex in columns.indices) {
                    val col = columns[colIndex]
                    val x = colIndex * cellSizePx + cellSizePx * 0.5f
                    val headRow = (col.headY / cellSizePx).toInt()

                    for (step in 0 until col.trailLength) {
                        val row = headRow - step
                        val y = row * cellSizePx
                        if (y < -cellSizePx || y > maxHeight + cellSizePx) continue

                        val charIdx = ((row + col.charOffset + colIndex * 7 + (if (step == 0) framePulse else 0)) and 0x7FFFFFFF) % MATRIX_CHARS.size
                        val ch = MATRIX_CHARS[charIdx].toString()

                        val progress = 1f - (step.toFloat() / col.trailLength.toFloat())
                        val alpha = (progress * progress * 255f * clampedBrightness).toInt().coerceIn(0, 255)

                        val paint = when {
                            step == 0 -> {
                                headPaint.setARGB((255 * clampedBrightness).toInt().coerceIn(20, 255), 210, 255, 220)
                                headPaint
                            }
                            col.isBrightColumn && step <= 4 -> {
                                brightTrailPaint.setARGB(alpha, 0, 255, 65)
                                brightTrailPaint
                            }
                            else -> {
                                darkTrailPaint.setARGB(alpha, 0, 143, 17)
                                darkTrailPaint
                            }
                        }
                        nativeCanvas.drawText(ch, x, y, paint)
                    }
                }
            }
        }
    }
}
