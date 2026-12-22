package com.aayanrehman.realphotostudio.camera

import android.os.SystemClock
import androidx.camera.core.ImageProxy
import kotlin.math.abs

/** The moon in a frame. Positions and [size] are fractions; [size] is a part of the frame height. */
data class MoonReading(val centerX: Float, val centerY: Float, val size: Float, val blown: Float, val peak: Int)

/** Finds one bright, compact shape on a dark sky. Returns null when there is none. */
fun findMoon(grid: LumaGrid): MoonReading? {
    var max = 0
    for (y in 0 until grid.height) for (x in 0 until grid.width) max = maxOf(max, grid[x, y])
    // The sky is dark. A lit room or a white wall is not.
    if (max < 60 || grid.mean() > 90f) return null
    val limit = maxOf(45, max / 2)
    val seen = BooleanArray(grid.width * grid.height)
    var best: MoonReading? = null
    var bestArea = 0
    val stack = ArrayDeque<Int>()
    for (start in seen.indices) {
        if (seen[start] || grid[start % grid.width, start / grid.width] < limit) continue
        var left = grid.width; var right = 0; var top = grid.height; var bottom = 0
        var area = 0; var white = 0; var peak = 0
        stack.addLast(start)
        seen[start] = true
        while (stack.isNotEmpty()) {
            val at = stack.removeLast()
            val x = at % grid.width
            val y = at / grid.width
            left = minOf(left, x); right = maxOf(right, x); top = minOf(top, y); bottom = maxOf(bottom, y)
            area++
            peak = maxOf(peak, grid[x, y])
            if (grid[x, y] >= 250) white++
            for ((nx, ny) in listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1)) {
                if (nx !in 0 until grid.width || ny !in 0 until grid.height) continue
                val next = ny * grid.width + nx
                if (!seen[next] && grid[nx, ny] >= limit) { seen[next] = true; stack.addLast(next) }
            }
        }
        val w = right - left + 1
        val h = bottom - top + 1
        // A half moon is about 0.5 wide. A street light with a long glow or a window is not compact.
        val compact = w.toFloat() / h in 0.4f..2.5f && area > w * h * 0.45f && maxOf(w, h) < grid.width * 0.95f
        if (compact && area >= 6 && area > bestArea) {
            bestArea = area
            best = MoonReading((left + right + 1) / 2f / grid.width, (top + bottom + 1) / 2f / grid.height, maxOf(w, h).toFloat() / grid.height, white.toFloat() / area, peak)
        }
    }
    return best
}

/** Looks for the moon two times each second. The camera needs that time to use new settings. */
class MoonAnalyzer(private val onMoon: (MoonReading?) -> Unit) : FrameReader {
    private var last = 0L

    override fun analyze(proxy: ImageProxy) {
        proxy.use {
            val now = SystemClock.elapsedRealtime()
            if (now - last < 500) return
            last = now
            val plane = proxy.planes[0]
            onMoon(findMoon(LumaGrid.from(plane.buffer, proxy.width, proxy.height, plane.rowStride, proxy.imageInfo.rotationDegrees, rows = 360)))
        }
    }

    override fun close() = Unit
}

enum class MoonStep { FIND, CENTER, ADJUST, STEADY, READY }

/** The next change for the camera. [still] is null when the phone has no motion sensor. */
data class MoonPlan(val step: MoonStep, val zoom: Float, val pro: ProSettings, val exposure: Int)

fun planMoon(moon: MoonReading?, zoom: Float, pro: ProSettings, exposure: Int, limits: CameraLimits, still: Boolean?): MoonPlan {
    fun plan(step: MoonStep, newZoom: Float = zoom, newPro: ProSettings = pro, newExposure: Int = exposure) = MoonPlan(step, newZoom, newPro, newExposure)
    if (moon == null) return plan(MoonStep.FIND)
    // Zoom moves things away from the middle, so the moon must be there first.
    if (abs(moon.centerX - 0.5f) > 0.18f || abs(moon.centerY - 0.5f) > 0.18f) return plan(MoonStep.CENTER)

    val wantedZoom = (zoom * (MOON_SIZE / moon.size).coerceIn(0.6f, 1.5f)).coerceIn(limits.zoom)
    if (abs(moon.size - MOON_SIZE) > 0.1f && abs(wantedZoom - zoom) > 0.15f) return plan(MoonStep.ADJUST, newZoom = wantedZoom)

    val tooBright = moon.blown > 0.03f
    val tooDark = moon.peak < 130
    if (tooBright || tooDark) {
        val shutter = pro.shutter
        val range = limits.shutter
        if (limits.manual && shutter != null && range != null) {
            val next = (shutter * if (tooBright) 0.65 else 1.4).toLong().coerceIn(range.first, SLOWEST.coerceIn(range))
            if (next != shutter) return plan(MoonStep.ADJUST, newPro = pro.copy(shutter = next))
        } else {
            val next = (exposure + if (tooBright) -1 else 1).coerceIn(limits.exposure)
            if (next != exposure) return plan(MoonStep.ADJUST, newExposure = next)
        }
    }
    return plan(if (still == false) MoonStep.STEADY else MoonStep.READY)
}

private const val MOON_SIZE = 0.33f
private const val SLOWEST = 1_000_000_000L / 60
