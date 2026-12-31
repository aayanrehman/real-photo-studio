package com.aayanrehman.realphotostudio.ui

import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import com.aayanrehman.realphotostudio.camera.FaceSpot
import com.aayanrehman.realphotostudio.camera.Grade
import com.aayanrehman.realphotostudio.camera.Part
import kotlin.math.exp
import kotlin.math.hypot

/** The same work as [com.aayanrehman.realphotostudio.camera.Tone], for the live picture. */
internal const val LIGHT_SHADER = """
uniform shader picture;
uniform float2 size;
uniform float4 faces[4];
uniform float ev; uniform float face; uniform float shadows; uniform float highlights; uniform float warmth; uniform float depth; uniform float color; uniform float wipe;
const float3 W = float3(0.299, 0.587, 0.114);
half4 main(float2 at) {
  float2 uv = at / size;
  float3 c = picture.eval(at).rgb;
  if (uv.x > wipe) return half4(half3(c), 1.0);
  float l = dot(c, W);
  float near = 0.0;
  for (int i = 0; i < 4; i++) {
    float2 d = (uv - faces[i].xy) * float2(size.x / size.y, 1.0) / max(faces[i].z, 0.001) / float2(0.85, 1.15);
    near = max(near, faces[i].w * exp(-dot(d, d) * 1.1));
  }
  near *= 1.0 - 0.75 * smoothstep(0.72, 0.98, l);
  float push = ev + face * near;
  float3 x = pow(max(c, float3(0.0001)), float3(2.2)) * exp2(push);
  float top = exp2(max(push, 0.0));
  float much = clamp(push * 3.0, 0.0, 1.0);
  if (much > 0.0) {
    float3 bent = 0.62 + 0.38 * (1.0 - exp(-(x - 0.62) / 0.38)) / (1.0 - exp(-(top - 0.62) / 0.38));
    x = mix(x, mix(x, bent, step(float3(0.62), x)), much);
  }
  c = pow(clamp(x, 0.0, 1.0), float3(1.0 / 2.2));
  l = dot(c, W);
  float dark = 1.0 - l;
  float t = l + shadows * 0.6 * l * dark * dark * dark + highlights * 0.12 * smoothstep(0.5, 0.8, l) * (1.0 - smoothstep(0.85, 1.0, l));
  c *= t / max(l, 0.001);
  c *= float3(1.0 + 0.16 * warmth, 1.0 + 0.02 * warmth, 1.0 - 0.16 * warmth);
  c = clamp(c, 0.0, 1.0);
  c = mix(c, c * c * (3.0 - 2.0 * c), depth * 0.5);
  c = mix(float3(dot(c, W)), c, 1.0 + color * 0.6);
  return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
}
"""

/**
 * Shows the light on the live picture, so that the screen is the same as the photo. This needs Android 13.
 * On older phones the live picture stays as it is, and only the photo gets the light.
 */
internal class LiveLight(private val view: View) {
    private class Moving(val spot: FaceSpot, val x: Float, val y: Float, val height: Float)

    private var now = Grade.PLAIN
    private var goal = Grade.PLAIN
    private var faces = emptyList<Moving>()
    private var shown: List<Any?>? = null
    private var wipeAt = 0L
    private var last = 0L
    /** Null after an error. A phone can refuse the shader. Then the camera works without it. */
    private var shader: Any? = if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(LIGHT_SHADER) }.getOrNull() else null
    val able: Boolean get() = shader != null

    /** With [show], the light comes in from one side, so that the user sees before and after. */
    fun set(look: Grade, show: Boolean, nowMs: Long) {
        goal = look
        if (show && !look.plain) {
            now = look
            wipeAt = nowMs
        }
    }

    /** The places of the faces on the screen. They move slowly, so that the light does not jump. */
    fun follow(spots: List<FaceSpot>) {
        faces = spots.take(4).map { new ->
            val old = faces.find { hypot(it.spot.x - new.x, it.spot.y - new.y) < new.height }
            Moving(new, old?.x ?: new.x, old?.y ?: new.y, old?.height ?: new.height)
        }
    }

    /** Draws one step. Call it for each frame of the screen. [filter] is the filter that the user selected. */
    fun step(nowMs: Long, filter: FloatArray?) {
        val shader = shader
        if (Build.VERSION.SDK_INT < 33 || shader !is RuntimeShader || view.width == 0) return
        val part = 1 - exp(-(nowMs - last).coerceIn(0, 100) / 260f)
        last = nowMs
        now = if (Part.entries.all { kotlin.math.abs(goal[it] - now[it]) < 0.004 }) goal else now.toward(goal, part.toDouble())
        faces = faces.map { Moving(it.spot, it.x + (it.spot.x - it.x) * part, it.y + (it.spot.y - it.y) * part, it.height + (it.spot.height - it.height) * part) }
        val gone = (nowMs - wipeAt) / WIPE_MS
        val wipe = if (gone >= 1f) 2f else gone * gone * (3 - 2 * gone)
        val plain = now.plain && goal.plain
        // Without a change there is nothing to draw again. A face counts only when it gets its own light.
        val spots = if (now[Part.FACE] > 0.01) faces.map { listOf(it.x, it.y, it.height).map { value -> (value * 300).toInt() } } else emptyList()
        val key = if (plain) listOf(null, filter) else listOf(now, spots, wipe, view.width, view.height, filter)
        if (key == shown) return
        shown = key
        draw(shader, plain, wipe, filter)
    }

    @RequiresApi(33)
    private fun draw(shader: RuntimeShader, plain: Boolean, wipe: Float, filter: FloatArray?) {
        val light = if (plain) null else {
            shader.setFloatUniform("size", view.width.toFloat(), view.height.toFloat())
            shader.setFloatUniform("faces", FloatArray(16) { i -> faces.getOrNull(i / 4)?.let { floatArrayOf(it.x, it.y, it.height, 1f)[i % 4] } ?: 0f })
            for ((name, part) in NAMES) shader.setFloatUniform(name, now[part].toFloat())
            shader.setFloatUniform("wipe", wipe)
            RenderEffect.createRuntimeShaderEffect(shader, "picture")
        }
        val color = filter?.let(::ColorMatrixColorFilter)
        view.setRenderEffect(
            when {
                color == null -> light
                light == null -> RenderEffect.createColorFilterEffect(color)
                else -> RenderEffect.createColorFilterEffect(color, light)
            },
        )
    }

    private companion object {
        const val WIPE_MS = 1_500f
        val NAMES = listOf("ev" to Part.EV, "face" to Part.FACE, "shadows" to Part.SHADOWS, "highlights" to Part.HIGHLIGHTS, "warmth" to Part.WARMTH, "depth" to Part.DEPTH, "color" to Part.COLOR)
    }
}
