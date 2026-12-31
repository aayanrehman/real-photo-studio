package com.aayanrehman.realphotostudio.camera

import android.content.Context
import android.util.Base64
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.tanh
import org.json.JSONArray
import org.json.JSONObject

private const val W = 45
private const val H = 60

/** What the model sees: a picture of 45 x 60 points, and how near each point is to a face. Values are 0 to 1. */
class SmallPicture(val image: FloatArray, val close: FloatArray)

/** The small picture for the model. One point is the mean of all points in its place. */
internal fun shrink(picture: Pixels, faces: List<FaceSpot>): SmallPicture {
    val image = FloatArray(W * H * 3)
    val close = FloatArray(W * H)
    for (y in 0 until H) for (x in 0 until W) {
        var r = 0
        var g = 0
        var b = 0
        var n = 0
        val x0 = x * picture.width / W
        val y0 = y * picture.height / H
        for (py in y0 until ((y + 1) * picture.height / H).coerceAtLeast(y0 + 1)) for (px in x0 until ((x + 1) * picture.width / W).coerceAtLeast(x0 + 1)) {
            val color = picture.colors[py * picture.width + px]
            r += color shr 16 and 255
            g += color shr 8 and 255
            b += color and 255
            n++
        }
        val at = y * W + x
        image[at * 3] = r / 255f / n
        image[at * 3 + 1] = g / 255f / n
        image[at * 3 + 2] = b / 255f / n
        close[at] = (faces.take(4).maxOfOrNull { nearX((x + 0.5) / W, it, 0.75) * nearY((y + 0.5) / H, it) } ?: 0.0).toFloat()
    }
    return SmallPicture(image, close)
}

/**
 * The trained eye: a small model that sets the light, the contrast and the color together. It learned from finished photos of photographers.
 * See docs/TRAINING.md. It runs on the phone, and no picture leaves it. docs/iphone/js/look.js does the same work.
 */
class TrainedEye(file: String) {
    private val low: DoubleArray
    private val high: DoubleArray
    private val parts = HashMap<String, FloatArray>()

    init {
        val json = JSONObject(file)
        fun JSONArray.numbers() = DoubleArray(length()) { getDouble(it) }
        low = json.getJSONArray("low").numbers()
        high = json.getJSONArray("high").numbers()
        val bytes = Base64.decode(json.getString("data"), Base64.DEFAULT)
        val order = json.getJSONArray("order")
        var at = 0
        for (i in 0 until order.length()) {
            val name = order.getString(i)
            val size = json.getJSONObject("shapes").getJSONArray(name).numbers().fold(1.0) { a, b -> a * b }.toInt()
            parts[name] = FloatArray(size) { half((bytes[at++].toInt() and 255) or ((bytes[at++].toInt() and 255) shl 8)) }
        }
    }

    /** A number with 16 bits. */
    private fun half(v: Int): Float {
        val e = v shr 10 and 31
        val m = (v and 1023) / 1024f
        val size = if (e > 0) 2f.pow(e - 15) * (1 + m) else 2f.pow(-14) * m
        return if (v shr 15 == 1) -size else size
    }

    private class Layer(val values: FloatArray, val channels: Int, val width: Int, val height: Int)

    private fun conv(input: Layer, name: String): Layer {
        val weight = parts.getValue("$name.weight")
        val bias = parts.getValue("$name.bias")
        val w = input.width
        val h = input.height
        val nw = (w + 1) / 2
        val nh = (h + 1) / 2
        val result = FloatArray(bias.size * nw * nh)
        for (o in bias.indices) for (y in 0 until nh) for (x in 0 until nw) {
            var sum = bias[o]
            for (c in 0 until input.channels) for (ky in 0..2) {
                val py = y * 2 + ky - 1
                if (py < 0 || py >= h) continue
                for (kx in 0..2) {
                    val px = x * 2 + kx - 1
                    if (px in 0 until w) sum += input.values[(c * h + py) * w + px] * weight[((o * input.channels + c) * 3 + ky) * 3 + kx]
                }
            }
            result[(o * nh + y) * nw + x] = if (sum > 0) sum else sum * 0.1f
        }
        return Layer(result, bias.size, nw, nh)
    }

    private fun line(input: FloatArray, name: String): FloatArray {
        val weight = parts.getValue("$name.weight")
        val bias = parts.getValue("$name.bias")
        return FloatArray(bias.size) { o -> var sum = bias[o]; for (i in input.indices) sum += input[i] * weight[o * input.size + i]; sum }
    }

    private fun stats(picture: SmallPicture): FloatArray {
        val n = W * H
        val l = FloatArray(n)
        val s = FloatArray(n)
        val mean = FloatArray(3)
        val face = FloatArray(3)
        var some = 0
        for (i in 0 until n) {
            val r = picture.image[i * 3]
            val g = picture.image[i * 3 + 1]
            val b = picture.image[i * 3 + 2]
            val most = maxOf(r, g, b)
            l[i] = r * 0.299f + g * 0.587f + b * 0.114f
            s[i] = (most - minOf(r, g, b)) / most.coerceAtLeast(0.02f)
            mean[0] += r / n; mean[1] += g / n; mean[2] += b / n
            if (picture.close[i] > 0.7f) { some++; face[0] += l[i]; face[1] += s[i]; face[2] += r - b }
        }
        fun at(list: FloatArray): FloatArray = list.sortedArray().let { sorted -> FloatArray(PLACES.size) { sorted[minOf(n - 1, (n * PLACES[it]).toInt())] } }
        val d = some.coerceAtLeast(1)
        return at(l) + at(s) + mean + floatArrayOf(face[0] / d, face[1] / d, face[2] / d, if (some > 0) 1f else 0f)
    }

    /** The settings that a photographer would probably use. */
    fun suggest(picture: SmallPicture): Grade {
        val n = W * H
        val input = FloatArray(n * 4)
        for (i in 0 until n) {
            for (c in 0..2) input[c * n + i] = picture.image[i * 3 + c] * 2 - 1
            input[3 * n + i] = picture.close[i] * 2 - 1
        }
        val deep = listOf("c1", "c2", "c3").fold(Layer(input, 4, W, H), ::conv)
        val size = deep.width * deep.height
        val mean = FloatArray(deep.channels) { c -> var sum = 0f; for (i in 0 until size) sum += deep.values[c * size + i]; sum / size }
        val inner = line(mean + stats(picture), "f1").also { for (i in it.indices) if (it[i] < 0) it[i] *= 0.1f }
        val last = line(inner, "f2")
        return Grade(last.mapIndexed { i, value ->
            // Some settings go only one way: face light, shadows, highlights.
            if (low[i] == 0.0 || high[i] == 0.0) (if (low[i] != 0.0) low[i] else high[i]) / (1 + exp(2.5 - value))
            else tanh(value.toDouble()).let { if (it > 0) it * high[i] else -it * low[i] }
        })
    }

    companion object {
        private val PLACES = doubleArrayOf(0.01, 0.05, 0.25, 0.5, 0.75, 0.95, 0.99)
        const val FILE = "look-2.json"

        fun load(context: Context) = TrainedEye(context.assets.open(FILE).use { it.readBytes().decodeToString() })
    }
}
