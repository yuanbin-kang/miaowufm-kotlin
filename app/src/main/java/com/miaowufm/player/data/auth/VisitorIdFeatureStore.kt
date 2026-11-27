package com.miaowufm.player.data.auth

import android.content.Context
import java.security.SecureRandom

/**
 * App visitor identity. This is intentionally separate from DeviceIdFeatureStore:
 * the device ID is used by the session/device-management protocol, while this
 * ID is the value users may copy into the mini-program authorization center.
 */
object VisitorIdFeatureStore {
    private const val PREFS_NAME = "miaowu_visitor_id_feature"
    private const val KEY_VISITOR_ID = "visitor_id"
    private const val PREFIX = "mv-"
    private const val HEX_LENGTH = 12
    private val random = SecureRandom()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedVisitorId: String? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        cachedVisitorId = null
        getVisitorIdOrNull()
    }

    fun getVisitorIdOrNull(): String? {
        cachedVisitorId?.let { return it }
        val context = appContext ?: return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_VISITOR_ID, null)?.trim()?.lowercase()
        if (existing != null && isValid(existing)) {
            cachedVisitorId = existing
            return existing
        }

        val bytes = ByteArray(HEX_LENGTH / 2)
        random.nextBytes(bytes)
        val generated = PREFIX + bytes.joinToString(separator = "") { "%02x".format(it.toInt() and 0xff) }
        prefs.edit().putString(KEY_VISITOR_ID, generated).apply()
        cachedVisitorId = generated
        return generated
    }

    private fun isValid(value: String): Boolean =
        Regex("^${PREFIX}[0-9a-f]{${HEX_LENGTH}}$").matches(value)
}
