package com.miaowufm.player.data.api

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.miaowufm.player.BuildConfig
import com.miaowufm.player.data.model.EnvironmentSecurityConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.net.NetworkInterface
import java.util.Locale

/**
 * 资源安全环境检测。
 * 命中后上层按普通网络不可用处理，不向用户暴露具体检测项。
 */
object NetworkEnvironment {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var securityConfig: EnvironmentSecurityConfig = EnvironmentSecurityConfig()

    private data class EnvironmentSnapshot(
        val vpn: Boolean,
        val proxy: Boolean,
        val capture: Boolean,
        val emulator: Boolean,
        val multiOpen: Boolean,
        val root: Boolean,
        val tamper: Boolean
    )

    @Volatile
    private var cachedSnapshot: EnvironmentSnapshot? = null

    @Volatile
    private var cachedSnapshotAtMs: Long = 0L

    fun initialize(context: Context) {
        appContext = context.applicationContext
        invalidateSnapshot()
    }

    fun configureSecurity(config: EnvironmentSecurityConfig?) {
        securityConfig = config ?: EnvironmentSecurityConfig()
        invalidateSnapshot()
    }

    private fun invalidateSnapshot() {
        cachedSnapshot = null
        cachedSnapshotAtMs = 0L
    }

    fun securityHeaders(context: Context? = appContext): Map<String, String> {
        val snapshot = environmentSnapshot(context)
        return linkedMapOf(
            "X-MW-ENV-VPN" to boolHeader(snapshot.vpn),
            "X-MW-ENV-PROXY" to boolHeader(snapshot.proxy),
            "X-MW-ENV-CAPTURE" to boolHeader(snapshot.capture),
            "X-MW-ENV-EMULATOR" to boolHeader(snapshot.emulator),
            "X-MW-ENV-MULTI-OPEN" to boolHeader(snapshot.multiOpen),
            "X-MW-ENV-ROOT" to boolHeader(snapshot.root),
            "X-MW-ENV-TAMPER" to boolHeader(snapshot.tamper)
        )
    }

    fun isRestrictedEnvironment(context: Context? = appContext): Boolean {
        val config = securityConfig
        if (!config.enabled) return false
        val snapshot = environmentSnapshot(context)
        return (config.vpn && snapshot.vpn) ||
            (config.proxy && snapshot.proxy) ||
            (config.capture && snapshot.capture) ||
            (config.emulator && snapshot.emulator) ||
            (config.multiOpen && snapshot.multiOpen) ||
            (config.root && snapshot.root) ||
            (config.tamper && snapshot.tamper)
    }

    @Synchronized
    private fun environmentSnapshot(context: Context?): EnvironmentSnapshot {
        val now = SystemClock.elapsedRealtime()
        cachedSnapshot?.takeIf { now - cachedSnapshotAtMs <= SNAPSHOT_TTL_MS }?.let { return it }

        val target = context ?: appContext
        val vpn = isVpnActive(target)
        val proxy = isProxyEnabled()
        val snapshot = EnvironmentSnapshot(
            vpn = vpn,
            proxy = proxy,
            capture = isPacketCaptureEnvironment(target),
            emulator = isEmulator(),
            multiOpen = isLikelyMultiOpen(target),
            root = isRooted(),
            tamper = isDebugOrHooked(target)
        )
        cachedSnapshot = snapshot
        cachedSnapshotAtMs = now
        return snapshot
    }

    fun isVpnActive(context: Context? = appContext): Boolean = vpnReasons(context).isNotEmpty()

    fun vpnReasons(context: Context? = appContext): List<String> {
        val reasons = linkedSetOf<String>()
        val cm = context?.applicationContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val active = cm?.activeNetwork
                val caps = active?.let { cm.getNetworkCapabilities(it) }
                if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                    reasons.add("当前活动网络包含 VPN 通道")
                }
            }
        }
        runCatching {
            NetworkInterface.getNetworkInterfaces()?.asSequence()?.forEach { item ->
                val name = item.name.orEmpty().lowercase(Locale.ROOT)
                if (item.isUp && listOf("tun", "tap", "ppp", "pptp", "ipsec", "wg", "utun", "vpn").any { name.contains(it) }) {
                    reasons.add("发现疑似 VPN 网卡：${item.name}")
                }
            }
        }
        return reasons.toList()
    }

    fun proxyDescription(): String? {
        val httpHost = System.getProperty("http.proxyHost").orEmpty()
        val httpPort = System.getProperty("http.proxyPort").orEmpty()
        val httpsHost = System.getProperty("https.proxyHost").orEmpty()
        val httpsPort = System.getProperty("https.proxyPort").orEmpty()
        return when {
            httpHost.isNotBlank() -> "HTTP 代理：$httpHost${if (httpPort.isNotBlank()) ":$httpPort" else ""}"
            httpsHost.isNotBlank() -> "HTTPS 代理：$httpsHost${if (httpsPort.isNotBlank()) ":$httpsPort" else ""}"
            else -> null
        }
    }

    fun activeNetworkSummary(context: Context? = appContext): String {
        val cm = context?.applicationContext?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "无法读取网络状态"
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "当前没有可用网络"
        val transports = buildList {
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi-Fi")
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("蜂窝")
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("以太网")
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE)) add("Wi-Fi Aware")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && caps.hasTransport(NetworkCapabilities.TRANSPORT_LOWPAN)) add("LoWPAN")
        }.ifEmpty { listOf("未知网络") }
        val flags = buildList {
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) add("可联网")
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) add("已验证") else add("未验证")
            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) add("可能需要网页认证")
        }
        return (transports + flags).joinToString(" · ")
    }

    private fun boolHeader(value: Boolean): String = if (value) "1" else "0"

    private fun isProxyEnabled(): Boolean {
        return try {
            val host = System.getProperty("http.proxyHost").orEmpty()
            val port = System.getProperty("http.proxyPort").orEmpty()
            val httpsHost = System.getProperty("https.proxyHost").orEmpty()
            val httpsPort = System.getProperty("https.proxyPort").orEmpty()
            host.isNotBlank() || port.isNotBlank() || httpsHost.isNotBlank() || httpsPort.isNotBlank()
        } catch (_: Exception) {
            false
        }
    }

    private fun isPacketCaptureEnvironment(context: Context? = appContext): Boolean {
        if (isProxyEnabled()) return true
        if (isVpnActive(context)) return true

        // 调试包需要与抓包/诊断工具共存；正式包仍执行下方的定向包名检查。
        if (BuildConfig.DEBUG) return false

        val suspiciousPackages = setOf(
            "app.greyshirts.sslcapture",
            "com.guoshi.httpcanary",
            "com.guoshi.httpcanary.premium",
            "com.minhui.networkcapture",
            "com.reqable.android",
            "com.emanuelef.remote_capture",
            "com.charlesproxy.android",
            "com.fiddler.android",
            "org.proxydroid",
            "com.github.megatronking.netbare",
            "com.evbadroid.proxymon"
        )
        if (suspiciousPackages.any { packageName -> isPackageInstalled(context, packageName) }) {
            return true
        }

        val certDirs = arrayOf(
            "/data/misc/user/0/cacerts-added",
            "/data/misc/keychain/certs-added",
            "/data/misc/keystore/user_0"
        )
        return certDirs.any { path ->
            runCatching {
                val dir = File(path)
                dir.exists() && dir.listFiles()?.isNotEmpty() == true
            }.getOrDefault(false)
        }
    }

    private fun isPackageInstalled(context: Context?, packageName: String): Boolean {
        val manager = context?.packageManager ?: return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                manager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    private fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase(Locale.ROOT)
        val model = Build.MODEL.orEmpty().lowercase(Locale.ROOT)
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        val device = Build.DEVICE.orEmpty().lowercase(Locale.ROOT)
        val product = Build.PRODUCT.orEmpty().lowercase(Locale.ROOT)
        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.ROOT)
        val board = Build.BOARD.orEmpty().lowercase(Locale.ROOT)
        val host = Build.HOST.orEmpty().lowercase(Locale.ROOT)

        return fingerprint.startsWith("generic") || fingerprint.contains("vbox") || fingerprint.contains("test-keys") ||
            model.contains("google_sdk") || model.contains("emulator") || model.contains("android sdk built for") ||
            manufacturer.contains("genymotion") || manufacturer.contains("netease") || manufacturer.contains("microvirt") || manufacturer.contains("ldplayer") ||
            brand.startsWith("generic") || device.startsWith("generic") || product.contains("sdk") || product.contains("emulator") ||
            hardware.contains("goldfish") || hardware.contains("ranchu") || hardware.contains("vbox") || hardware.contains("nox") || hardware.contains("ttvm") ||
            board.contains("goldfish") || board.contains("android") || (host.contains("build") && product.contains("vbox")) ||
            File("/dev/qemu_pipe").exists() || File("/dev/qemu_trace").exists() ||
            File("/system/lib/libc_malloc_debug_qemu.so").exists() || File("/sys/qemu_trace").exists()
    }

    private fun isLikelyMultiOpen(context: Context? = appContext): Boolean {
        val dataDir = try {
            context?.applicationInfo?.dataDir.orEmpty().lowercase(Locale.ROOT)
        } catch (_: Exception) {
            ""
        }
        val packageName = context?.packageName.orEmpty().lowercase(Locale.ROOT)
        val suspiciousPath = listOf(
            "/parallel", "/virtual", "/dual", "/clone", "/island", "/xspace", "/999/", "/user/999/",
            "com.lody.virtual", "parallelspace", "dualspace", "cloneapp", "virtualxposed", "taichi"
        ).any { dataDir.contains(it) }
        val packageMismatch = dataDir.isNotBlank() && packageName.isNotBlank() && !dataDir.contains(packageName)
        return suspiciousPath || packageMismatch
    }

    private fun isRooted(): Boolean {
        val paths = arrayOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/vendor/bin/su", "/su/bin/su",
            "/system/app/Superuser.apk", "/system/app/Magisk.apk", "/data/adb/magisk"
        )
        return paths.any { File(it).exists() }
    }

    private fun isDebugOrHooked(context: Context? = appContext): Boolean {
        val hooked = runCatching {
            val markers = listOf("frida", "xposed", "substrate", "lsposed")
            File("/proc/self/maps")
                .takeIf { it.canRead() }
                ?.useLines { lines ->
                    lines.any { line ->
                        val lower = line.lowercase(Locale.ROOT)
                        markers.any(lower::contains)
                    }
                }
                ?: false
        }.getOrDefault(false)
        if (hooked) return true

        val adbEnabled = runCatching {
            val resolver = context?.contentResolver ?: return@runCatching false
            Settings.Global.getInt(resolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        if (!adbEnabled) return false

        // 正式包恢复原项目的 ADB/调试环境拦截；Debug 包仅豁免 ADB，
        // 防止 Android Studio 调试时客户端与服务端同时把全部业务 API 拦截。
        val appDebuggable = runCatching {
            val flags = context?.applicationInfo?.flags ?: 0
            flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        }.getOrDefault(false)
        return !appDebuggable
    }

    // VPN/代理变化无需逐请求扫描；定期刷新即可，服务端仍独立校验会话与权限。
    private const val SNAPSHOT_TTL_MS = 30_000L
}

class ServerResourceGuardInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val baseHost = runCatching { RetrofitClient.baseUrl.toHttpUrlOrNull()?.host }.getOrNull().orEmpty()
        if (baseHost.isNotBlank() && request.url.host.equals(baseHost, ignoreCase = true) && NetworkEnvironment.isRestrictedEnvironment()) {
            throw IOException("网络不可用")
        }
        return chain.proceed(request)
    }
}
