package com.bikenav.remote

import com.bikenav.core.Destination
import com.bikenav.core.RideState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteProtocolTest {
    private val json = Json

    @Test
    fun stateUsesVersionedFlatSchema() {
        val state = RideState(
            revision = 42,
            destination = Destination("1", "Place", "Address", 12.0, 77.0),
            speedMetersPerSecond = 8.5,
        )
        val message = json.parseToJsonElement(stateMessage(state)).jsonObject
        assertEquals("state", message.getValue("type").jsonPrimitive.content)
        assertEquals(42L, message.getValue("revision").jsonPrimitive.long)
        assertEquals(8.5, message.getValue("speedMetersPerSecond").jsonPrimitive.double, 0.0)
        assertEquals("Place", message.getValue("destination").jsonObject.getValue("name").jsonPrimitive.content)
        assertEquals(0, message.getValue("searchResults").jsonArray.size)
    }

    @Test
    fun acknowledgementsAndErrorsKeepRequestId() {
        val ack = json.parseToJsonElement(ackMessage("request-1")).jsonObject
        assertEquals("request-1", ack.getValue("requestId").jsonPrimitive.content)
        val error = json.parseToJsonElement(errorMessage("request-2", "INVALID_COMMAND", "Rejected")).jsonObject
        assertEquals("request-2", error.getValue("requestId").jsonPrimitive.content)
        assertEquals("INVALID_COMMAND", error.getValue("code").jsonPrimitive.content)
    }
}
