package com.aayanrehman.realphotostudio.camera

import com.aayanrehman.realphotostudio.shoot.nextFullMoon
import com.aayanrehman.realphotostudio.shoot.nextGoldenAlert
import com.aayanrehman.realphotostudio.shoot.nextMoonAlert
import com.aayanrehman.realphotostudio.shoot.sunset
import java.nio.ByteBuffer
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyTest {
    private val limits = CameraLimits(1f..20f, -12..12, true, 50..6400, 100_000L..8_000_000_000L, 10f)

    private fun sky(cx: Float, cy: Float, radius: Float, light: Int = 200, dark: Int = 5) = LumaGrid(96, 128, IntArray(96 * 128) {
        if (hypot(it % 96 - cx * 96, it / 96 - cy * 128) <= radius) light else dark
    })

    @Test fun findsTheMoon() {
        val moon = findMoon(sky(0.4f, 0.6f, 12f))!!
        assertEquals(0.4f, moon.centerX, 0.02f)
        assertEquals(0.6f, moon.centerY, 0.02f)
        assertEquals(24f / 128, moon.size, 0.02f)
        assertNull(findMoon(sky(0.5f, 0.5f, 0f, dark = 5)))
        assertNull("a bright room", findMoon(sky(0.5f, 0.5f, 12f, light = 255, dark = 150)))
    }

    /** Lets the plan control a pretend camera until it is ready. */
    @Test fun thePlanMakesAGoodMoon() {
        var zoom = 5f
        var pro = ProSettings(iso = 100, shutter = 16_000_000)
        var steps = 0
        while (steps++ < 40) {
            val light = (pro.shutter!! / 16_000_000f * 700).toInt().coerceAtMost(255)
            val plan = planMoon(findMoon(sky(0.5f, 0.5f, zoom * 1.6f, light)), zoom, pro, 0, limits, still = true)
            if (plan.step == MoonStep.READY) break
            assertEquals(MoonStep.ADJUST, plan.step)
            zoom = plan.zoom
            pro = plan.pro
        }
        assertTrue("ready after $steps steps", steps < 40)
        assertTrue(pro.shutter!! < 16_000_000)
        assertEquals(MoonStep.CENTER, planMoon(findMoon(sky(0.2f, 0.5f, 10f)), 5f, pro, 0, limits, true).step)
        assertEquals(MoonStep.FIND, planMoon(null, 5f, pro, 0, limits, true).step)
        assertEquals(MoonStep.STEADY, planMoon(findMoon(sky(0.5f, 0.5f, 21f)), 5f, pro, 0, limits, false).step)
    }

    @Test fun joiningABurstRemovesGrain() {
        val size = 80
        fun clean(x: Int, y: Int) = if (hypot(x - 40f, y - 40f) < 28) 120f + 40f * ((x / 8 + y / 8) % 2) else 5f
        val random = Random(1)
        val patches = List(8) { n ->
            val shift = n % 3 - 1
            Patch(size, Array(3) { ByteArray(size * size) { i -> (clean(i % size - shift, i / size) + 20 + random.nextFloat() * 40 - 20).toInt().toByte() } })
        }
        fun error(patch: Patch, shift: Int): Double {
            var sum = 0.0
            for (y in 10 until 70) for (x in 10 until 70) sum += abs(patch.luma(x, y) - 20 - clean(x - shift, y))
            return sum / 3600
        }
        val single = patches.indices.minOf { error(patches[it], it % 3 - 1) }
        val joined = (-1..1).minOf { error(stack(patches.take(5)), it) }
        assertTrue("single $single, joined $joined", joined < single * 0.65)
    }

    @Test fun gridIsUpright() {
        // A 4 x 2 buffer. The bright pixel is at the top left of the buffer.
        val buffer = ByteBuffer.wrap(ByteArray(8).also { it[0] = 200.toByte() })
        assertEquals(200, LumaGrid.from(buffer, 4, 2, 4, 0)[0, 0])
        assertEquals(200, LumaGrid.from(buffer, 4, 2, 4, 90)[1, 0])
        assertEquals(200, LumaGrid.from(buffer, 4, 2, 4, 180)[3, 1])
        assertEquals(200, LumaGrid.from(buffer, 4, 2, 4, 270)[0, 3])
    }

    @Test fun plainWallAndBusyRoom() {
        val wall = LumaGrid(96, 128, IntArray(96 * 128) { 150 + it % 2 })
        val room = LumaGrid(96, 128, IntArray(96 * 128) { if ((it % 96 / 3 + it / 96 / 3) % 2 == 0) 60 else 180 })
        assertTrue(wall.edges(Region.FULL) < 0.01f)
        assertTrue(room.edges(Region.FULL) > 0.4f)
        assertTrue(sky(0.7f, 0.5f, 30f).side(Region(0.2f, 0.2f, 0.8f, 0.8f)) > 0.3f)
    }

    @Test fun scenesKeepTheBrightness() {
        fun metered(ev: Double) = Metered(1.8 * 1.8 * 100 * 1e9 / Math.pow(2.0, ev), 1.8f)
        assertEquals(7f, metered(7.0).ev, 0.01f)
        assertEquals(Scene.OUTDOOR, sceneFor(metered(14.0), 1, null))
        assertEquals(Scene.PORTRAIT, sceneFor(metered(7.0), 1, null))
        assertEquals(Scene.LOW_LIGHT, sceneFor(metered(2.0), 1, null))
        assertEquals(Scene.NIGHT_SKY, sceneFor(metered(-3.0), 0, true))
        for ((ev, scene) in listOf(14.0 to Scene.OUTDOOR, 7.0 to Scene.PORTRAIT, 4.0 to Scene.LOW_LIGHT)) {
            val pro = scene.settings(metered(ev), limits)
            val stops = abs(Math.log(pro.iso!! * pro.shutter!!.toDouble() / metered(ev).product) / Math.log(2.0))
            assertTrue("$scene is $stops stops away", stops < 0.6)
        }
    }

    @Test fun moonAndSunTimes() {
        fun near(expected: String, actual: Instant?, minutes: Long) {
            assertNotNull(actual)
            assertTrue("$actual, not $expected", Duration.between(Instant.parse(expected), actual).abs().toMinutes() <= minutes)
        }
        // Published times of full moons.
        near("2026-01-03T10:03:00Z", nextFullMoon(Instant.parse("2025-12-20T00:00:00Z")), 15)
        near("2025-10-07T03:48:00Z", nextFullMoon(Instant.parse("2025-09-20T00:00:00Z")), 15)
        // New Delhi, 21 December: about 17:29 Indian time.
        near("2025-12-21T11:59:00Z", sunset(LocalDate.of(2025, 12, 21), 28.61, 77.21), 5)
        val india = ZoneOffset.ofHoursMinutes(5, 30)
        val now = Instant.parse("2026-12-22T00:00:00Z")
        val golden = nextGoldenAlert(now, india, 28.61, 77.21)!!
        assertEquals(DayOfWeek.SATURDAY, golden.atOffset(india).dayOfWeek)
        assertEquals(19, nextMoonAlert(now, india).atOffset(india).hour)
        assertTrue(nextMoonAlert(now, india) > now)
    }
}
