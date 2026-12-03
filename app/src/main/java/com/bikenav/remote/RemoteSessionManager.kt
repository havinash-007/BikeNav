package com.bikenav.remote

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

class RemoteSessionManager(
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val random = SecureRandom()
    private val sessions = ConcurrentHashMap<String, Long>()
    @Volatile private var pairingToken: String? = null
    @Volatile private var pairingExpiresAt: Long = 0

    @Synchronized
    fun rotatePairingToken(): String {
        sessions.clear()
        return newToken().also {
            pairingToken = it
            pairingExpiresAt = clock() + PAIRING_VALIDITY_MILLIS
        }
    }

    @Synchronized
    fun pair(candidate: String): String? {
        val expected = pairingToken ?: return null
        if (clock() > pairingExpiresAt || !secureEquals(expected, candidate)) return null
        pairingToken = null
        pairingExpiresAt = 0
        return newToken().also { sessions[it] = clock() }
    }

    fun isValidSession(candidate: String?): Boolean {
        if (candidate.isNullOrEmpty()) return false
        return sessions.keys.any { secureEquals(it, candidate) }
    }

    @Synchronized
    fun revokeAll() {
        pairingToken = null
        pairingExpiresAt = 0
        sessions.clear()
    }

    private fun newToken(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun secureEquals(left: String, right: String): Boolean =
        MessageDigest.isEqual(left.toByteArray(Charsets.UTF_8), right.toByteArray(Charsets.UTF_8))

    companion object { const val PAIRING_VALIDITY_MILLIS = 10 * 60 * 1000L }
}
