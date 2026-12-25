package com.aayanrehman.realphotostudio.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * The small rewards of the app: a press that gives way, a step that pops, sparks for a new photo.
 * Each one follows something that the user did. Nothing here moves when the phone has animations off.
 */

val Marigold = Color(0xFFFFB938)
private val Coral = Color(0xFFFF7A59)
private val Cream = Color(0xFFFFE9BF)

fun motionOn() = ValueAnimator.areAnimatorsEnabled()

internal fun <T> bouncy() = spring<T>(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow)

/** The control becomes a little smaller under the finger. */
@Composable
fun Modifier.gives(touch: InteractionSource, down: Float = 0.96f): Modifier {
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && motionOn()) down else 1f, spring(0.55f, Spring.StiffnessMedium), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/** Jumps one time when [on] becomes true. It does not jump when the screen opens. */
@Composable
fun Modifier.pops(on: Boolean): Modifier {
    val scale = remember { Animatable(1f) }
    val before = remember { booleanArrayOf(on) }
    LaunchedEffect(on) {
        if (on && !before[0] && motionOn()) {
            scale.snapTo(1.35f)
            scale.animateTo(1f, bouncy())
        }
        before[0] = on
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

private class Spark(val angle: Float, val speed: Float, val size: Float, val color: Color, val spin: Float, val start: Float)

/** One burst of sparks from the edge of the photo. [big] is for a finished set. */
@Composable
fun Sparks(start: Boolean, modifier: Modifier = Modifier, big: Boolean = false) {
    val time = remember { Animatable(0f) }
    val sparks = remember(big) {
        val random = Random(7)
        List(if (big) 90 else 44) {
            Spark(
                random.nextFloat() * 2f * PI.toFloat(), 0.35f + random.nextFloat() * 0.65f, 0.6f + random.nextFloat(),
                listOf(Marigold, Marigold, Cream, Coral).random(random), random.nextFloat() * 540f - 270f, random.nextFloat() * 0.12f,
            )
        }
    }
    LaunchedEffect(start) { if (start && motionOn()) time.animateTo(1f, tween(if (big) 1900 else 1300, easing = LinearEasing)) }
    Canvas(modifier) {
        val now = time.value
        if (now <= 0f || now >= 1f) return@Canvas
        sparks.forEach { spark ->
            val age = ((now - spark.start) / (1f - spark.start)).coerceIn(0f, 1f)
            if (age <= 0f) return@forEach
            // Fast at first, then slow. The weight pulls them down.
            val far = 1f - (1f - age) * (1f - age) * (1f - age)
            val x = center.x + cos(spark.angle) * size.width * (0.44f + 0.26f * far * spark.speed)
            val y = center.y + sin(spark.angle) * size.height * (0.42f + 0.2f * far * spark.speed) + age * age * 90.dp.toPx()
            val wide = 5.dp.toPx() * spark.size
            rotate(spark.spin * age, Offset(x, y)) {
                drawRoundRect(spark.color.copy(alpha = 1f - age * age), Offset(x - wide / 2, y - wide), Size(wide, wide * 2), CornerRadius(wide / 2))
            }
        }
    }
}

/** A new photo lands in the small picture beside the shutter. The first one is quiet. */
@Composable
fun Modifier.arrives(key: Any): Modifier {
    val scale = remember { Animatable(1f) }
    val before = remember { arrayOf(key) }
    LaunchedEffect(key) {
        if (key != before[0] && motionOn()) {
            scale.snapTo(0.5f)
            scale.animateTo(1f, bouncy())
        }
        before[0] = key
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}
