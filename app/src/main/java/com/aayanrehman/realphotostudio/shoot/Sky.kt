package com.aayanrehman.realphotostudio.shoot

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** The first full moon after [from]. The formula is from Meeus, Astronomical Algorithms. The error is some minutes. */
fun nextFullMoon(from: Instant): Instant {
    val years = (from.epochSecond / 86_400.0 + 2_440_587.5 - 2_451_545.0) / 365.25
    var k = floor(years * 12.3685) - 1.5
    while (true) {
        val moon = fullMoon(k)
        if (moon > from) return moon
        k++
    }
}

private fun fullMoon(k: Double): Instant {
    val t = k / 1236.85
    fun rad(degrees: Double) = Math.toRadians(degrees % 360)
    val sun = rad(2.5534 + 29.1053567 * k)
    val moon = rad(201.5643 + 385.81693528 * k)
    val f = rad(160.7108 + 390.67050284 * k)
    val day = 2_451_550.09766 + 29.530588861 * k + 0.00015437 * t * t -
        0.40614 * sin(moon) + 0.17302 * sin(sun) + 0.01614 * sin(2 * moon) + 0.01043 * sin(2 * f) +
        0.00734 * sin(moon - sun) - 0.00515 * sin(moon + sun)
    // The clock of the formula is about 70 seconds ahead of the usual clock.
    return Instant.ofEpochSecond(((day - 2_440_587.5) * 86_400 - 70).toLong())
}

/** The time of the sunset, or null near the poles when the sun does not set. */
fun sunset(date: LocalDate, latitude: Double, longitude: Double): Instant? {
    val noon = date.toEpochDay() + 2_440_587.5 + 0.5 - longitude / 360
    val days = noon - 2_451_545.0
    val anomaly = Math.toRadians((357.5291 + 0.98560028 * days) % 360)
    val center = 1.9148 * sin(anomaly) + 0.02 * sin(2 * anomaly) + 0.0003 * sin(3 * anomaly)
    val sun = Math.toRadians((Math.toDegrees(anomaly) + center + 180 + 102.9372) % 360)
    val transit = noon + 0.0053 * sin(anomaly) - 0.0069 * sin(2 * sun)
    val tilt = asin(sin(sun) * sin(Math.toRadians(23.44)))
    val angle = (sin(Math.toRadians(-0.833)) - sin(Math.toRadians(latitude)) * sin(tilt)) / (cos(Math.toRadians(latitude)) * cos(tilt))
    if (angle !in -1.0..1.0) return null
    return Instant.ofEpochSecond(((transit + Math.toDegrees(acos(angle)) / 360 - 2_440_587.5) * 86_400).toLong())
}

/** When the app must send the next alert. */
enum class SkyAlert { FULL_MOON, GOLDEN_HOUR }

/** Full moon: at 19:00 local time on that day. [offset] is the time zone of the phone. */
fun nextMoonAlert(now: Instant, offset: ZoneOffset): Instant {
    var from = now.minusSeconds(86_400)
    while (true) {
        val moon = nextFullMoon(from)
        val alert = moon.atOffset(offset).toLocalDate().atTime(19, 0).toInstant(offset)
        if (alert > now) return alert
        from = moon.plusSeconds(86_400)
    }
}

/** Golden hour: 60 minutes before the sunset, on Saturday and Sunday only, so that the alerts stay welcome. */
fun nextGoldenAlert(now: Instant, offset: ZoneOffset, latitude: Double, longitude: Double): Instant? {
    val today = now.atOffset(offset).toLocalDate()
    return (0L..8L).asSequence().map { today.plusDays(it) }.filter { it.dayOfWeek.value >= 6 }
        .mapNotNull { sunset(it, latitude, longitude)?.minusSeconds(3_600) }.firstOrNull { it > now }
}
