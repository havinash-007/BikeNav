package com.bikenav.core

object NavigationStateReducer {
    fun routeLoading(state: RideState, destination: Destination): RideState = state.copy(
        phase = RidePhase.ROUTE_LOADING,
        destination = destination,
        message = "Building route…",
        warning = "",
        routeDistanceMeters = null,
        routeDurationSeconds = null,
    ).next()

    fun preview(
        state: RideState,
        distanceMeters: Double,
        durationSeconds: Double,
        origin: String,
        warning: String = "",
    ): RideState = state.copy(
        phase = RidePhase.ROUTE_PREVIEW,
        routeDistanceMeters = distanceMeters,
        routeDurationSeconds = durationSeconds,
        routeOrigin = origin,
        message = "Route ready",
        warning = warning,
        nextInstruction = "",
        nextDistanceMeters = null,
        distanceRemainingMeters = distanceMeters,
        durationRemainingSeconds = durationSeconds,
        etaEpochMillis = null,
    ).next()

    fun navigating(state: RideState): RideState {
        if (state.phase != RidePhase.ROUTE_PREVIEW && state.phase != RidePhase.NAVIGATING) return state
        return state.copy(
            phase = RidePhase.NAVIGATING,
            message = "Navigation started",
        ).next()
    }

    fun stopped(state: RideState): RideState = state.copy(
        phase = RidePhase.IDLE,
        destination = null,
        nextInstruction = "",
        nextDistanceMeters = null,
        distanceRemainingMeters = null,
        durationRemainingSeconds = null,
        etaEpochMillis = null,
        routeDistanceMeters = null,
        routeDurationSeconds = null,
        routeOrigin = "",
        message = "Navigation stopped",
        warning = "",
    ).next()

    fun error(state: RideState, message: String): RideState = state.copy(
        phase = RidePhase.ERROR,
        message = message,
    ).next()
}
