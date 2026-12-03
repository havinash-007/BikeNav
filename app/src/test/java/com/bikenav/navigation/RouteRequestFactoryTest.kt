package com.bikenav.navigation

import com.bikenav.core.RiderSettings
import com.mapbox.api.directions.v5.DirectionsCriteria
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteRequestFactoryTest {
    @Test
    fun noExclusionsByDefault() {
        assertTrue(RouteRequestFactory.exclusions(RiderSettings()).isEmpty())
    }

    @Test
    fun independentAvoidancePreferences() {
        assertEquals(
            listOf(DirectionsCriteria.EXCLUDE_MOTORWAY),
            RouteRequestFactory.exclusions(RiderSettings(avoidHighways = true)),
        )
        assertEquals(
            listOf(DirectionsCriteria.EXCLUDE_TOLL),
            RouteRequestFactory.exclusions(RiderSettings(avoidTolls = true)),
        )
    }

    @Test
    fun combinesAvoidancePreferencesInStableOrder() {
        assertEquals(
            listOf(DirectionsCriteria.EXCLUDE_MOTORWAY, DirectionsCriteria.EXCLUDE_TOLL),
            RouteRequestFactory.exclusions(RiderSettings(avoidHighways = true, avoidTolls = true)),
        )
    }
}
