package com.aayanrehman.realphotostudio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.shoot.drawSealCore
import com.aayanrehman.realphotostudio.shoot.drawSealRing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The seal without movement. */
@Composable
fun SealMark(time: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val font = remember { titleFont(context) }
    Canvas(modifier) {
        drawIntoCanvas {
            it.nativeCanvas.drawSealRing(center.x, center.y, size.minDimension / 2, font)
            it.nativeCanvas.drawSealCore(center.x, center.y, size.minDimension / 2, font, time)
        }
    }
}

/**
 * The seal falls on the photo when [land] becomes true: it hits, sends out one wave, shines one time, and its words turn slowly.
 * [onHit] runs in the moment of the hit.
 */
@Composable
fun Seal(land: Boolean, time: Long, modifier: Modifier = Modifier, onHit: () -> Unit = {}) {
    val context = LocalContext.current
    val font = remember { titleFont(context) }
    val haptics = LocalHapticFeedback.current
    val fall = remember { Animatable(0f) }
    val size = remember { Animatable(1f) }
    val wave = remember { Animatable(0f) }
    val shine = remember { Animatable(0f) }
    val turn = remember { Animatable(0f) }
    LaunchedEffect(land) {
        if (!land) return@LaunchedEffect
        if (!motionOn()) {
            fall.snapTo(1f)
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            return@LaunchedEffect onHit()
        }
        delay(360)
        fall.animateTo(1f, tween(190, easing = FastOutLinearInEasing))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onHit()
        launch { wave.animateTo(1f, tween(800, easing = LinearOutSlowInEasing)) }
        launch { turn.animateTo(360f, infiniteRepeatable(tween(22_000, easing = LinearEasing))) }
        size.snapTo(0.84f)
        size.animateTo(1f, spring(0.38f, Spring.StiffnessMediumLow))
        shine.animateTo(1f, tween(1_100))
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            if (wave.value > 0f && wave.value < 1f) {
                drawCircle(Marigold.copy(alpha = 1f - wave.value), this.size.minDimension / 2 * (0.9f + 1.2f * wave.value), style = Stroke(3.dp.toPx()))
            }
        }
        Canvas(
            Modifier.fillMaxSize().graphicsLayer {
                val scale = size.value * (3f - 2f * fall.value)
                scaleX = scale
                scaleY = scale
                rotationZ = -38f * (1f - fall.value)
                alpha = (fall.value * 2.5f).coerceAtMost(1f)
                // The light must stay on the seal.
                compositingStrategy = CompositingStrategy.Offscreen
            },
        ) {
            val r = this.size.minDimension / 2
            drawIntoCanvas {
                val pen = it.nativeCanvas
                pen.save()
                pen.rotate(turn.value, center.x, center.y)
                pen.drawSealRing(center.x, center.y, r, font)
                pen.restore()
                pen.drawSealCore(center.x, center.y, r, font, time)
            }
            if (shine.value > 0f && shine.value < 1f) {
                val x = r * 2 * (shine.value * 2.4f - 0.7f)
                drawRect(
                    Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.8f), Color.Transparent), Offset(x - r * 0.35f, 0f), Offset(x + r * 0.35f, r * 0.3f)),
                    blendMode = BlendMode.SrcAtop,
                )
            }
        }
    }
}
