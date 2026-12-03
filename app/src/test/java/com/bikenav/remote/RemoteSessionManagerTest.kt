package com.bikenav.remote

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSessionManagerTest {
    @Test
    fun pairingIsSingleUseAndSessionCanBeRevoked() {
        val manager = RemoteSessionManager(clock = { 1000L })
        val pairing = manager.rotatePairingToken()
        assertNull(manager.pair("wrong"))
        val session = manager.pair(pairing)
        assertNotNull(session)
        assertNull(manager.pair(pairing))
        assertTrue(manager.isValidSession(session))
        manager.revokeAll()
        assertFalse(manager.isValidSession(session))
    }

    @Test
    fun pairingExpires() {
        var now = 1000L
        val manager = RemoteSessionManager(clock = { now })
        val pairing = manager.rotatePairingToken()
        now += RemoteSessionManager.PAIRING_VALIDITY_MILLIS + 1
        assertNull(manager.pair(pairing))
    }

    @Test
    fun rotatingInvalidatesPreviousSession() {
        val manager = RemoteSessionManager()
        val oldSession = manager.pair(manager.rotatePairingToken())
        manager.rotatePairingToken()
        assertFalse(manager.isValidSession(oldSession))
    }
}
