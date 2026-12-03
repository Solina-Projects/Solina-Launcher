/*
 * Copyright 2026, Solina-Projects
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.theme

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Sunrise and sunset times from latitude, longitude and date.
 *
 * Implemented from scratch from the standard public-domain NOAA solar
 * calculation (Julian day, solar mean longitude/anomaly, equation of
 * center, declination, equation of time, hour angle). No code was copied
 * from any launcher, library or other implementation; only the published
 * astronomical formulas were used.
 */
object SunriseSunsetCalculator {

    data class SunTimes(
        val sunriseMillis: Long,
        val sunsetMillis: Long,
    )

    /** Official zenith angle for sunrise/sunset, accounting for refraction. */
    private const val ZENITH_DEGREES = 90.833

    /**
     * Sunrise and sunset for [dateMillis] (any instant of that local day) at
     * [latitude]/[longitude], in milliseconds since the epoch, local time.
     * Returns null when the sun does not rise or does not set on that date
     * (polar day or polar night).
     */
    fun sunTimesFor(
        latitude: Double,
        longitude: Double,
        dateMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): SunTimes? {
        val localMidnightMillis = Calendar.getInstance(timeZone).apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val tzHours = timeZone.getOffset(localMidnightMillis) / 3_600_000.0

        val julianDay = localMidnightMillis / 86_400_000.0 + 2_440_587.5
        val julianCentury = (julianDay - 2_451_545.0) / 36_525.0
        val t = julianCentury

        val geomMeanLongSun = (280.46646 + t * (36_000.76983 + t * 0.0003032)).mod(360.0)
        val geomMeanAnomSun = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        val eccentEarthOrbit = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val sunEqOfCtr =
            sin(Math.toRadians(geomMeanAnomSun)) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
                sin(Math.toRadians(2.0 * geomMeanAnomSun)) * (0.019993 - 0.000101 * t) +
                sin(Math.toRadians(3.0 * geomMeanAnomSun)) * 0.000289
        val sunTrueLong = geomMeanLongSun + sunEqOfCtr
        val sunAppLong = sunTrueLong - 0.00569 - 0.00478 *
            sin(Math.toRadians(125.04 - 1934.136 * t))
        val meanObliqEcliptic =
            23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val obliqCorr = meanObliqEcliptic + 0.00256 * cos(Math.toRadians(125.04 - 1934.136 * t))
        val sunDeclination = Math.toDegrees(
            asin(sin(Math.toRadians(obliqCorr)) * sin(Math.toRadians(sunAppLong))),
        )
        val varY = tan(Math.toRadians(obliqCorr / 2.0)).let { it * it }
        val eqOfTimeMinutes = 4.0 * Math.toDegrees(
            varY * sin(Math.toRadians(2.0 * geomMeanLongSun)) -
                2.0 * eccentEarthOrbit * sin(Math.toRadians(geomMeanAnomSun)) +
                4.0 * eccentEarthOrbit * varY * sin(Math.toRadians(geomMeanAnomSun)) *
                cos(Math.toRadians(2.0 * geomMeanLongSun)) -
                0.5 * varY * varY * sin(Math.toRadians(4.0 * geomMeanLongSun)) -
                1.25 * eccentEarthOrbit * eccentEarthOrbit *
                sin(Math.toRadians(2.0 * geomMeanAnomSun)),
        )

        val latRad = Math.toRadians(latitude)
        val sinDeclination = sin(Math.toRadians(sunDeclination))
        val cosHourAngle = (cos(Math.toRadians(ZENITH_DEGREES)) - sin(latRad) * sinDeclination) /
            (cos(latRad) * cos(Math.toRadians(sunDeclination)))
        // |cos| > 1 means the sun never rises (polar night) or never sets (polar day).
        if (cosHourAngle > 1.0 || cosHourAngle < -1.0) return null

        val hourAngleDegrees = Math.toDegrees(acos(cosHourAngle))
        val solarNoonMinutes = 720.0 - 4.0 * longitude - eqOfTimeMinutes + tzHours * 60.0
        val sunriseMinutes = solarNoonMinutes - hourAngleDegrees * 4.0
        val sunsetMinutes = solarNoonMinutes + hourAngleDegrees * 4.0
        return SunTimes(
            sunriseMillis = localMidnightMillis + (sunriseMinutes * 60_000L).toLong(),
            sunsetMillis = localMidnightMillis + (sunsetMinutes * 60_000L).toLong(),
        )
    }
}
