package com.miaowufm.player.web

import fi.iki.elonen.NanoHTTPD
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

data class LanWebSession(val id: String, val csrf: String, var lastSeen: Long)

class LanWebSessionStore {
    companion object {
        private const val SESSION_COOKIE = "mwfm_session"
        private const val TTL_MS = 30 * 60 * 1000L
        private const val MAX_SESSIONS = 4
    }

    private val random = SecureRandom()
    private val sessions = LinkedHashMap<String, LanWebSession>()
    private var pairingToken: String = newToken()

    @Synchronized fun pairingToken(): String = pairingToken

    @Synchronized fun pair(candidate: String?): LanWebSession? {
        if (candidate.isNullOrBlank() || !secureEquals(candidate, pairingToken)) return null
        val session = newSession()
        sessions[session.id] = session
        while (sessions.size > MAX_SESSIONS) sessions.remove(sessions.keys.first())
        return session
    }

    @Synchronized fun authenticate(headers: Map<String, String>): LanWebSession? {
        val id = headers.entries.firstOrNull { it.key.equals("cookie", ignoreCase = true) }
            ?.value.orEmpty().split(';').map { it.trim() }
            .firstOrNull { it.startsWith("$SESSION_COOKIE=") }
            ?.substringAfter('=')?.trim().orEmpty()
        val session = sessions[id] ?: return null
        if (System.currentTimeMillis() - session.lastSeen > TTL_MS) {
            sessions.remove(id)
            return null
        }
        session.lastSeen = System.currentTimeMillis()
        return session
    }

    @Synchronized fun clear() {
        sessions.clear()
        pairingToken = newToken()
    }

    fun cookie(session: LanWebSession): String =
        "$SESSION_COOKIE=${session.id}; HttpOnly; SameSite=Strict; Path=/; Max-Age=${TTL_MS / 1000}"

    fun csrfMatches(session: LanWebSession, headers: Map<String, String>): Boolean =
        headers.entries.firstOrNull { it.key.equals("x-csrf-token", ignoreCase = true) }
            ?.value?.let { secureEquals(it, session.csrf) } == true

    private fun newSession() = LanWebSession(newToken(), newToken(), System.currentTimeMillis())

    private fun newToken(): String {
        val bytes = ByteArray(32)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun secureEquals(left: String, right: String): Boolean {
        return java.security.MessageDigest.isEqual(left.toByteArray(), right.toByteArray())
    }
}
