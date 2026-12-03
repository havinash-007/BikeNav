package com.bikenav.core

import kotlinx.serialization.Serializable

@Serializable
data class Destination(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
)

@Serializable
enum class RidePhase { IDLE, ROUTE_LOADING, ROUTE_PREVIEW, NAVIGATING, ERROR }

@Serializable
enum class ThemePreference { AUTO, DAY, NIGHT }

@Serializable
data class RideState(
    val revision: Long = 0,
    val phase: RidePhase = RidePhase.IDLE,
    val online: Boolean = true,
    val locationAvailable: Boolean = false,
    val muted: Boolean = false,
    val avoidHighways: Boolean = false,
    val avoidTolls: Boolean = false,
    val searching: Boolean = false,
    val destination: Destination? = null,
    val searchResults: List<Destination> = emptyList(),
    val recents: List<Destination> = emptyList(),
    val nextInstruction: String = "",
    val nextDistanceMeters: Double? = null,
    val speedMetersPerSecond: Double? = null,
    val distanceRemainingMeters: Double? = null,
    val durationRemainingSeconds: Double? = null,
    val etaEpochMillis: Long? = null,
    val routeDistanceMeters: Double? = null,
    val routeDurationSeconds: Double? = null,
    val routeOrigin: String = "",
    val message: String = "",
    val warning: String = "",
) {
    fun next(copy: RideState.() -> RideState = { this }): RideState =
        this.copy().copy(revision = revision + 1)
}

@Serializable
data class OfflineRegionInfo(
    val id: String,
    val name: String,
    val progress: Int = 0,
    val downloading: Boolean = false,
    val complete: Boolean = false,
    val message: String = "",
)

data class RiderSettings(
    val muted: Boolean = false,
    val avoidHighways: Boolean = false,
    val avoidTolls: Boolean = false,
    val theme: ThemePreference = ThemePreference.AUTO,
    val keepAwake: Boolean = true,
)
