package com.miaowufm.player.security

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import com.miaowufm.player.BuildConfig
import java.security.MessageDigest

/**
 * 发布包签名完整性校验。调试构建跳过；正式构建必须与构建配置中的证书 SHA-256 一致。
 * 该校验用于阻止普通重签名和二次打包，服务端仍需继续校验会话、设备和业务权限。
 */
object AntiCloneGuard {
    fun enforce(context: Context) {
        if (BuildConfig.DEBUG) return
        check(isTrusted(context)) { "Application signature verification failed" }
    }

    fun isTrusted(context: Context): Boolean {
        if (BuildConfig.DEBUG) return true
        val expected = BuildConfig.MIAOWU_RELEASE_CERT_SHA256
            .replace(":", "")
            .lowercase()
            .takeIf { it.matches(Regex("[0-9a-f]{64}")) }
            ?: return false
        return signingCertificates(context).any { signature -> sha256(signature) == expected }
    }

    private fun signingCertificates(context: Context): Array<Signature> {
        val packageInfo = packageInfo(context) ?: return emptyArray()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptyArray()
            if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures ?: emptyArray()
        }
    }

    private fun packageInfo(context: Context): PackageInfo? {
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                manager.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull()
    }

    private fun sha256(signature: Signature): String = MessageDigest.getInstance("SHA-256")
        .digest(signature.toByteArray())
        .joinToString("") { byte -> "%02x".format(byte) }
}
