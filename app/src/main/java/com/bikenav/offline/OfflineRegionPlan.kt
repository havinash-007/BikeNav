package com.bikenav.offline

import com.mapbox.maps.CoordinateBounds

object OfflineRegionPlan {
    const val MIN_ZOOM = 10
    const val MAX_ZOOM = 16
    const val MAX_SPAN_DEGREES = 0.25

    fun validationError(bounds: CoordinateBounds): String? {
        val latSpan = bounds.northeast.latitude() - bounds.southwest.latitude()
        val lonSpan = bounds.northeast.longitude() - bounds.southwest.longitude()
        if (latSpan <= 0 || lonSpan <= 0) return "Move the map to a valid area and try again."
        if (latSpan > MAX_SPAN_DEGREES || lonSpan > MAX_SPAN_DEGREES) {
            return "Zoom in to a smaller area, approximately 25 km across or less."
        }
        return null
    }
}
