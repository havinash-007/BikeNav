package com.bikenav.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationStateReducerTest {
    private val destination = Destination("place-1", "Test place", "Test address", 12.9, 77.5)

    @Test
    fun routePreviewThenNavigationThenStop() {
        val idle = RideState()
        val loading = NavigationStateReducer.routeLoading(idle, destination)
        assertEquals(RidePhase.ROUTE_LOADING, loading.phase)
        assertEquals(destination, loading.destination)

        val preview = NavigationStateReducer.preview(loading, 4500.0, 720.0, "ONLINE")
        assertEquals(RidePhase.ROUTE_PREVIEW, preview.phase)
        assertEquals(4500.0, preview.distanceRemainingMeters)

        val navigating = NavigationStateReducer.navigating(preview)
        assertEquals(RidePhase.NAVIGATING, navigating.phase)

        val stopped = NavigationStateReducer.stopped(navigating)
        assertEquals(RidePhase.IDLE, stopped.phase)
        assertEquals(null, stopped.destination)
        assertEquals(null, stopped.distanceRemainingMeters)
        assertTrue(stopped.revision > idle.revision)
    }

    @Test
    fun navigationCannotStartWithoutPreview() {
        val idle = RideState()
        assertEquals(idle, NavigationStateReducer.navigating(idle))
    }

    @Test
    fun previewClearsStaleWarningAndInstruction() {
        val state = RideState(
            phase = RidePhase.ROUTE_LOADING,
            destination = destination,
            warning = "Old warning",
            nextInstruction = "Old instruction",
        )
        val preview = NavigationStateReducer.preview(state, 1000.0, 120.0, "ONBOARD")
        assertEquals("", preview.warning)
        assertEquals("", preview.nextInstruction)
        assertEquals("ONBOARD", preview.routeOrigin)
    }
}
