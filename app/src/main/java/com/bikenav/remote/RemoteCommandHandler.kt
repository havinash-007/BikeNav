package com.bikenav.remote

import com.bikenav.navigation.CameraCommand
import com.bikenav.navigation.NavigationController

class RemoteCommandHandler(private val navigation: NavigationController) {
    private val searchTimes = ArrayDeque<Long>()

    @Synchronized
    fun handle(text: String): String {
        val command = try {
            remoteJson.decodeFromString(RemoteCommand.serializer(), text)
        } catch (_: Exception) {
            return errorMessage(null, "INVALID_MESSAGE", "Send a valid BikeNav command.")
        }
        if (command.type != "command" || command.requestId.isBlank() || command.requestId.length > 64) {
            return errorMessage(null, "INVALID_MESSAGE", "Command type and request ID are invalid.")
        }
        val id = command.requestId
        return try {
            when (command.command) {
                "search" -> {
                    val query = command.query?.trim().orEmpty()
                    if (query.isEmpty() || query.length > 256) throw RemoteException("Enter between 1 and 256 characters.")
                    allowSearch()
                    navigation.search(query)
                }
                "selectSearchResult" -> navigation.selectSearchResult(validId(command.id))
                "selectSavedDestination" -> navigation.selectSavedDestination(validId(command.id))
                "startNavigation" -> navigation.startNavigation()
                "stopNavigation" -> navigation.stopNavigation()
                "setMuted" -> navigation.setMuted(command.muted ?: throw RemoteException("Mute value is required."))
                "setAvoidHighways" -> navigation.setAvoidHighways(command.avoid ?: throw RemoteException("Avoid value is required."))
                "setAvoidTolls" -> navigation.setAvoidTolls(command.avoid ?: throw RemoteException("Avoid value is required."))
                "recenter" -> navigation.sendCameraCommand(CameraCommand.RECENTER)
                "overview" -> navigation.sendCameraCommand(CameraCommand.OVERVIEW)
                "zoom" -> when (command.direction) {
                    "in" -> navigation.sendCameraCommand(CameraCommand.ZOOM_IN)
                    "out" -> navigation.sendCameraCommand(CameraCommand.ZOOM_OUT)
                    else -> throw RemoteException("Zoom direction must be in or out.")
                }
                "ping" -> Unit
                else -> throw RemoteException("Unknown command.")
            }
            ackMessage(id)
        } catch (error: RemoteException) {
            errorMessage(id, "INVALID_COMMAND", error.message ?: "Command rejected.")
        } catch (_: Exception) {
            errorMessage(id, "COMMAND_FAILED", "The command could not be completed. Try again.")
        }
    }

    private fun validId(value: String?): String {
        val id = value?.trim().orEmpty()
        if (id.isEmpty() || id.length > 128) throw RemoteException("Destination ID is invalid or expired.")
        return id
    }

    private fun allowSearch() {
        val now = System.currentTimeMillis()
        while (searchTimes.firstOrNull()?.let { now - it > SEARCH_WINDOW_MILLIS } == true) {
            searchTimes.removeFirst()
        }
        if (searchTimes.size >= MAX_SEARCHES_PER_WINDOW) {
            throw RemoteException("Searching too quickly. Wait a moment and try again.")
        }
        searchTimes.addLast(now)
    }

    private class RemoteException(message: String) : IllegalArgumentException(message)

    private companion object {
        const val MAX_SEARCHES_PER_WINDOW = 5
        const val SEARCH_WINDOW_MILLIS = 10_000L
    }
}
