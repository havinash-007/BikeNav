package com.bikenav.remote

import com.bikenav.core.RideState
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

const val REMOTE_PROTOCOL_VERSION = 1
const val MAX_REMOTE_MESSAGE_BYTES = 16 * 1024

val remoteJson = Json {
    ignoreUnknownKeys = false
    explicitNulls = false
}

@Serializable
data class PairRequest(val pairingToken: String = "")

@Serializable
data class PairResponse(val sessionToken: String, val websocketPath: String)

@Serializable
data class RemoteCommand(
    val type: String,
    val requestId: String,
    val command: String,
    val query: String? = null,
    val id: String? = null,
    val muted: Boolean? = null,
    val avoid: Boolean? = null,
    val direction: String? = null,
)

fun stateMessage(state: RideState): String = buildJsonObject {
    put("type", "state")
    put("revision", state.revision)
    put("phase", state.phase.name)
    put("online", state.online)
    put("locationAvailable", state.locationAvailable)
    put("muted", state.muted)
    put("avoidHighways", state.avoidHighways)
    put("avoidTolls", state.avoidTolls)
    put("searching", state.searching)
    put("destination", remoteJson.encodeToJsonElement(state.destination))
    put("searchResults", remoteJson.encodeToJsonElement(state.searchResults))
    put("recents", remoteJson.encodeToJsonElement(state.recents))
    put("nextInstruction", state.nextInstruction)
    putNullable("nextDistanceMeters", state.nextDistanceMeters)
    putNullable("speedMetersPerSecond", state.speedMetersPerSecond)
    putNullable("distanceRemainingMeters", state.distanceRemainingMeters)
    putNullable("durationRemainingSeconds", state.durationRemainingSeconds)
    putNullable("etaEpochMillis", state.etaEpochMillis)
    putNullable("routeDistanceMeters", state.routeDistanceMeters)
    putNullable("routeDurationSeconds", state.routeDurationSeconds)
    put("routeOrigin", state.routeOrigin)
    put("message", state.message)
    put("warning", state.warning)
}.toString()

fun ackMessage(requestId: String): String = buildJsonObject {
    put("type", "ack")
    put("requestId", requestId)
}.toString()

fun errorMessage(requestId: String?, code: String, message: String): String = buildJsonObject {
    put("type", "error")
    put("requestId", requestId.orEmpty())
    put("code", code)
    put("message", message)
}.toString()

private fun JsonObjectBuilder.putNullable(key: String, value: Number?) {
    put(key, value?.let { JsonPrimitive(it) } ?: JsonNull)
}
