// Based on frameworks/base/core/java/android/location/Location.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2007 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.location

import kotlin.math.*

/** Location fixes supplied by the caller, with Android's WGS84 geodesic calculation. */
class Location(var provider: String?) {
    var latitude: Double = 0.0
    var longitude: Double = 0.0
    var time: Long = 0
    var elapsedRealtimeNanos: Long = 0
    private var horizontalAccuracy: Float? = null

    var accuracy: Float
        get() = horizontalAccuracy ?: 0f
        set(value) { horizontalAccuracy = value }

    constructor(other: Location) : this(other.provider) {
        latitude = other.latitude
        longitude = other.longitude
        time = other.time
        elapsedRealtimeNanos = other.elapsedRealtimeNanos
        horizontalAccuracy = other.horizontalAccuracy
    }

    fun hasAccuracy(): Boolean = horizontalAccuracy != null
    fun removeAccuracy() { horizontalAccuracy = null }

    fun distanceTo(dest: Location): Float = geodesic(latitude, longitude, dest.latitude, dest.longitude).distance
    fun bearingTo(dest: Location): Float = geodesic(latitude, longitude, dest.latitude, dest.longitude).initialBearing

    companion object {
        fun distanceBetween(
            startLatitude: Double, startLongitude: Double, endLatitude: Double, endLongitude: Double,
            results: FloatArray?,
        ) {
            require(results != null && results.isNotEmpty()) { "results is null or has length < 1" }
            val geodesic = geodesic(startLatitude, startLongitude, endLatitude, endLongitude)
            results[0] = geodesic.distance
            if (results.size > 1) results[1] = geodesic.initialBearing
            if (results.size > 2) results[2] = geodesic.finalBearing
        }
    }
}

private data class Geodesic(val distance: Float, val initialBearing: Float, val finalBearing: Float)

/** Vincenty's inverse solution, with Android's ellipsoid and iteration limit. */
private fun geodesic(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Geodesic {
    val major = 6378137.0
    val minor = 6356752.3142
    val flattening = (major - minor) / major
    val eccentricity = (major * major - minor * minor) / (minor * minor)
    val longitudeDelta = lon2 * (PI / 180) - lon1 * (PI / 180)
    val reducedLat1 = atan((1 - flattening) * tan(lat1 * (PI / 180)))
    val reducedLat2 = atan((1 - flattening) * tan(lat2 * (PI / 180)))
    val cosLat1 = cos(reducedLat1)
    val cosLat2 = cos(reducedLat2)
    val sinLat1 = sin(reducedLat1)
    val sinLat2 = sin(reducedLat2)
    val cosLatProduct = cosLat1 * cosLat2
    val sinLatProduct = sinLat1 * sinLat2

    var lambda = longitudeDelta
    var cosLambda = 0.0
    var sinLambda = 0.0
    var sigma = 0.0
    var deltaSigma = 0.0
    var seriesA = 0.0
    for (iteration in 0 until 20) {
        val previousLambda = lambda
        cosLambda = cos(lambda)
        sinLambda = sin(lambda)
        val east = cosLat2 * sinLambda
        val north = cosLat1 * sinLat2 - sinLat1 * cosLat2 * cosLambda
        val sinSigma = sqrt(east * east + north * north)
        val cosSigma = sinLatProduct + cosLatProduct * cosLambda
        sigma = atan2(sinSigma, cosSigma)
        val sinAlpha = if (sinSigma == 0.0) 0.0 else cosLatProduct * sinLambda / sinSigma
        val cosAlphaSquared = 1 - sinAlpha * sinAlpha
        val cosMidpoint = if (cosAlphaSquared == 0.0) 0.0 else cosSigma - 2 * sinLatProduct / cosAlphaSquared
        val cosMidpointSquared = cosMidpoint * cosMidpoint
        val u = cosAlphaSquared * eccentricity
        seriesA = 1 + u / 16384 * (4096 + u * (-768 + u * (320 - 175 * u)))
        val seriesB = u / 1024 * (256 + u * (-128 + u * (74 - 47 * u)))
        val seriesC = flattening / 16 * cosAlphaSquared * (4 + flattening * (4 - 3 * cosAlphaSquared))
        deltaSigma = seriesB * sinSigma * (cosMidpoint + seriesB / 4 * (cosSigma * (-1 + 2 * cosMidpointSquared) -
            seriesB / 6 * cosMidpoint * (-3 + 4 * sinSigma * sinSigma) * (-3 + 4 * cosMidpointSquared)))
        lambda = longitudeDelta + (1 - seriesC) * flattening * sinAlpha * (sigma +
            seriesC * sinSigma * (cosMidpoint + seriesC * cosSigma * (-1 + 2 * cosMidpointSquared)))
        if (abs((lambda - previousLambda) / lambda) < 1e-12) break
    }

    return Geodesic(
        (minor * seriesA * (sigma - deltaSigma)).toFloat(),
        (atan2(cosLat2 * sinLambda, cosLat1 * sinLat2 - sinLat1 * cosLat2 * cosLambda).toFloat() * (180 / PI)).toFloat(),
        (atan2(cosLat1 * sinLambda, -sinLat1 * cosLat2 + cosLat1 * sinLat2 * cosLambda).toFloat() * (180 / PI)).toFloat(),
    )
}
