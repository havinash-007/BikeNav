package com.bikenav.offline

import com.mapbox.geojson.Point
import com.mapbox.maps.CoordinateBounds
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class OfflineRegionPlanTest {
    @Test
    fun acceptsSmallVisibleArea() {
        val bounds = CoordinateBounds(
            Point.fromLngLat(77.50, 12.90),
            Point.fromLngLat(77.60, 13.00),
        )
        assertNull(OfflineRegionPlan.validationError(bounds))
    }

    @Test
    fun rejectsOversizedArea() {
        val bounds = CoordinateBounds(
            Point.fromLngLat(70.0, 8.0),
            Point.fromLngLat(80.0, 20.0),
        )
        assertNotNull(OfflineRegionPlan.validationError(bounds))
    }
}
