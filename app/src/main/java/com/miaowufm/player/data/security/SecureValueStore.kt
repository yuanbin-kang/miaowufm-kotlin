package com.miaowufm.player.data.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 使用 Android Keystore 保护需要持久化的令牌和账号资料。
 * 读取旧版明文值时会原地迁移；密钥失效或密文损坏时返回 null，而不会把异常带到启动流程。
 */
object SecureValueStore {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "miaowufm_secure_preferences_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREFIX = "mwsec:v2:"
    private const val LEGACY_PREFIX = "mwsec:v1:"
    private const val TAG_BITS = 128

    fun getString(
        context: Context,
        prefs: SharedPreferences,
        key: String,
        defaultValue: String? = null
    ): String? {
        val stored = prefs.getString(key, null) ?: return defaultValue
        if (!stored.startsWith(PREFIX) && !stored.startsWith(LEGACY_PREFIX)) {
            return if (putString(context, prefs, key, stored)) {
                stored
            } else {
                prefs.edit().remove(key).apply()
                defaultValue
            }
        }
        return runCatching {
            when {
                stored.startsWith(PREFIX) -> decrypt(stored.removePrefix(PREFIX), key, useAssociatedData = true)
                else -> decrypt(stored.removePrefix(LEGACY_PREFIX), key, useAssociatedData = false).also { plaintext ->
                    check(putString(context, prefs, key, plaintext))
                }
            }
        }.getOrElse {
            prefs.edit().remove(key).apply()
            defaultValue
        }
    }

    fun putString(context: Context, prefs: SharedPreferences, key: String, value: String?): Boolean {
        if (value == null) return prefs.edit().remove(key).commit()
        val encoded = runCatching { PREFIX + encrypt(value, key) }.getOrNull() ?: return false
        return prefs.edit().putString(key, encoded).commit()
    }

    fun remove(prefs: SharedPreferences, vararg keys: String) {
        val editor = prefs.edit()
        keys.forEach(editor::remove)
        editor.apply()
    }

    private fun encrypt(value: String, preferenceKey: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            updateAAD(preferenceKey.toByteArray(StandardCharsets.UTF_8))
        }
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        val payload = ByteArray(1 + cipher.iv.size + encrypted.size)
        payload[0] = cipher.iv.size.toByte()
        cipher.iv.copyInto(payload, destinationOffset = 1)
        encrypted.copyInto(payload, destinationOffset = 1 + cipher.iv.size)
        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String, preferenceKey: String, useAssociatedData: Boolean): String {
        val payload = Base64.decode(encoded, Base64.NO_WRAP)
        require(payload.isNotEmpty())
        val ivLength = payload[0].toInt() and 0xFF
        require(ivLength in 12..32 && payload.size > 1 + ivLength)
        val iv = payload.copyOfRange(1, 1 + ivLength)
        val encrypted = payload.copyOfRange(1 + ivLength, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(TAG_BITS, iv))
            if (useAssociatedData) updateAAD(preferenceKey.toByteArray(StandardCharsets.UTF_8))
        }
        return String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
    }

    /**
     * 清数据后 Keystore 里还没有本 app 的别名，第一次加密会在调用线程做硬件级 generateKey()；
     * 首帧路径上的写入正好落在主线程，所以给启动流程一个提前把它挪到 IO 线程的入口。
     */
    fun warmUpSecretKey(): Boolean = runCatching { getOrCreateSecretKey(); true }.getOrDefault(false)

    @Synchronized
    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
