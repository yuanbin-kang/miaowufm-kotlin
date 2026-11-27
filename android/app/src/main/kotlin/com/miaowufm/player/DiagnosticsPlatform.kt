package com.miaowufm.player

import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Debug
import android.provider.Settings
import java.io.File
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Read-only, user-facing diagnostics bridge.
 *
 * These checks are deliberately isolated from getIdentity() and the security
 * request headers. They only populate the Settings diagnostics pages.
 */
internal object DiagnosticsPlatform {
    private val rootPaths = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su",
        "/system/bin/.ext/.su", "/system/xbin/daemonsu",
        "/system/usr/we-need-root/su-backup", "/system/app/Superuser.apk",
        "/system/app/SuperSU.apk", "/data/local/bin/su",
        "/data/local/xbin/su", "/data/local/su"
    )

    private val rootManagerPackages = linkedMapOf(
        "com.topjohnwu.magisk" to "Magisk",
        "io.github.vvb2060.magisk" to "Magisk Alpha",
        "me.weishu.kernelsu" to "KernelSU",
        "me.bmax.apatch" to "APatch",
        "eu.chainfire.supersu" to "SuperSU",
        "com.noshufou.android.su" to "Superuser",
        "com.noshufou.android.su.elite" to "Superuser Elite",
        "com.kingroot.kinguser" to "KingRoot",
        "com.kingo.root" to "Kingo Root",
        "com.kingouser.com" to "KingRoot",
        "com.koushikdutta.superuser" to "ClockworkMod Superuser",
        "com.thirdparty.superuser" to "Superuser",
        "com.yellowes.su" to "Superuser",
        "eu.chainfire.supersu.pro" to "SuperSU Pro",
        "me.phh.superuser" to "PHH Superuser",
        "com.devadvance.rootcloak" to "RootCloak",
        "com.devadvance.rootcloakplus" to "RootCloak Plus",
        "com.amphoras.hidemyroot" to "Hide My Root",
        "com.amphoras.hidemyrootadfree" to "Hide My Root Pro",
        "com.formyhm.hiderootPremium" to "Hide Root Premium",
        "com.zachspong.temprootremovejb" to "Temp Root Remover"
    )

    private val hookPackages = linkedMapOf(
        "org.lsposed.manager" to "LSPosed",
        "de.robv.android.xposed.installer" to "Xposed Installer",
        "com.solohsu.android.edxp.manager" to "EdXposed Manager",
        "org.meowcat.edxposed.manager" to "EdXposed Manager",
        "com.saurik.substrate" to "Cydia Substrate",
        "me.weishu.exp" to "VirtualXposed",
        "com.wind.cotter" to "太极"
    )

    private val privilegedToolPackages = linkedMapOf(
        "moe.shizuku.privileged.api" to "Shizuku",
        "org.lsposed.lspatch" to "LSPatch",
        "com.chelpus.lackypatch" to "Lucky Patcher",
        "bin.mt.plus" to "MT 管理器",
        "bin.mt.plus.canary" to "MT 管理器 Canary",
        "com.guoshi.httpcanary" to "HttpCanary",
        "com.minhui.networkcapture" to "Packet Capture",
        "app.greyshirts.sslcapture" to "Packet Capture",
        "com.emanuelef.remote_capture" to "PCAPdroid",
        "com.zune.gamekiller" to "GameKiller",
        "com.cih.game_cih" to "GameCIH"
    )

    private val virtualPackages = linkedMapOf(
        "com.lody.virtual" to "VirtualApp",
        "io.va.exposed" to "VA Exposed",
        "com.vmos.pro" to "VMOS Pro",
        "com.vmos.app" to "VMOS",
        "com.vmos.cn" to "VMOS",
        "com.x8zs.sandbox" to "X8 沙箱",
        "com.f1player" to "F1 虚拟机",
        "com.excelliance.dualaid" to "双开助手",
        "com.lbe.parallel" to "平行空间",
        "com.lbe.parallel.intl" to "Parallel Space",
        "com.parallel.space.lite" to "Parallel Space Lite",
        "com.bly.dkplat" to "多开分身",
        "com.bly.dkplat.pro" to "多开分身"
    )

    fun environment(context: Context): List<Map<String, Any?>> {
        val app = context.applicationContext
        val maps = readProcessMaps()
        return listOf(
            appBuildItem(app),
            debuggerItem(),
            developerOptionsItem(app),
            accessibilityServicesItem(app),
            rootBinaryItem(),
            rootManagerItem(app),
            magiskFamilyItem(),
            hookFrameworkItem(app, maps),
            privilegedToolsItem(app),
            fridaItem(maps),
            systemIntegrityItem(),
            virtualizationItem(app),
            emulatorItem()
        )
    }

    fun network(context: Context): Map<String, Any?> {
        val manager = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = manager?.activeNetwork
        val capabilities = runCatching {
            activeNetwork?.let { manager?.getNetworkCapabilities(it) }
        }.getOrNull()
        val reasons = linkedSetOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        ) {
            reasons.add("当前活动网络包含 VPN 通道")
        }
        runCatching {
            NetworkInterface.getNetworkInterfaces()?.asSequence()?.forEach { networkInterface ->
                val name = networkInterface.name.orEmpty().lowercase(Locale.ROOT)
                if (networkInterface.isUp &&
                    listOf("tun", "tap", "ppp", "pptp", "ipsec", "wg", "utun", "vpn")
                        .any { name.contains(it) }
                ) {
                    reasons.add("发现疑似 VPN 网卡：${networkInterface.name}")
                }
            }
        }
        val hasInternet = capabilities?.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) == true
        val validated = capabilities?.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_VALIDATED
        ) == true
        val captivePortal = capabilities?.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL
        ) == true
        val proxyResult = runCatching { proxyDescription() }
        return linkedMapOf(
            "hasInternet" to hasInternet,
            "validated" to validated,
            "validatedKnown" to (capabilities != null),
            "captivePortal" to captivePortal,
            "activeNetworkSummary" to activeNetworkSummary(capabilities),
            "vpnReasons" to reasons.toList(),
            "proxyDescription" to proxyResult.getOrNull(),
            "proxyKnown" to proxyResult.isSuccess
        )
    }

    private fun activeNetworkSummary(capabilities: NetworkCapabilities?): String {
        if (capabilities == null) return "当前没有可用网络"
        val transports = buildList {
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi-Fi")
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("蜂窝")
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("以太网")
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI_AWARE)
            ) add("Wi-Fi Aware")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 &&
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_LOWPAN)
            ) add("LoWPAN")
        }.ifEmpty { listOf("未知网络") }
        val flags = buildList {
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) add("可联网")
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) add("已验证") else add("未验证")
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)) add("可能需要网页认证")
        }
        return (transports + flags).joinToString(" · ")
    }

    private fun proxyDescription(): String? {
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

    private fun item(
        title: String,
        status: String,
        summary: String,
        detail: String = "",
        solution: String = ""
    ): Map<String, Any?> = linkedMapOf(
        "title" to title,
        "status" to status,
        "summary" to summary,
        "detail" to detail,
        "solution" to solution
    )

    private fun appBuildItem(context: Context): Map<String, Any?> {
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (debuggable) {
            item(
                "App 构建模式", "WARNING", "当前安装包允许调试",
                "android:debuggable 已开启，调试工具可附加到 App 进程。",
                "普通用户请安装正式 release 签名版本；开发者发布前关闭 debuggable，并使用正式签名重新构建。"
            )
        } else item("App 构建模式", "PASS", "当前为不可调试构建")
    }

    private fun debuggerItem(): Map<String, Any?> {
        val attached = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        return if (attached) {
            item(
                "调试器附加", "FAIL", "检测到调试器正在连接 App",
                solution = "断开 Android Studio/ADB 调试，强制停止 App 后重新打开；普通用户可重启手机并关闭 USB 调试。"
            )
        } else item("调试器附加", "PASS", "未检测到已附加调试器")
    }

    private fun developerOptionsItem(context: Context): Map<String, Any?> {
        val developerEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrDefault(false)
        val adbEnabled = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrDefault(false)
        return if (developerEnabled || adbEnabled) {
            val enabled = buildList {
                if (developerEnabled) add("开发者选项")
                if (adbEnabled) add("USB/无线调试")
            }.joinToString("、")
            item(
                "开发者与 ADB", "WARNING", "已开启：$enabled",
                "开启调试不等于设备已被攻击，但会扩大被本机调试或自动化控制的范围。",
                "不需要调试时，在系统设置中关闭 USB 调试、无线调试和开发者选项，并撤销已授权的调试电脑。"
            )
        } else item("开发者与 ADB", "PASS", "开发者选项与 ADB 未开启")
    }

    private fun accessibilityServicesItem(context: Context): Map<String, Any?> {
        val raw = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
        }.getOrDefault("")
        val services = raw.split(':')
            .mapNotNull { ComponentName.unflattenFromString(it.trim()) }
            .map { component -> "${component.packageName}/${component.className.substringAfterLast('.')}" }
            .distinct()
        return if (services.isNotEmpty()) {
            item(
                "无障碍/自动化服务", "WARNING", "检测到已启用的无障碍服务",
                services.joinToString("\n"),
                "进入系统设置的无障碍页面，关闭不认识或不再使用的自动点击、脚本、按键映射等服务；读屏等确有需要的服务可保留。"
            )
        } else item("无障碍/自动化服务", "PASS", "未检测到已启用的无障碍服务")
    }

    private fun rootBinaryItem(): Map<String, Any?> {
        val foundPaths = rootPaths.filter { runCatching { File(it).exists() }.getOrDefault(false) }
        val commandHits = listOf("su", "busybox").mapNotNull { command ->
            runCommand("sh", "-c", "command -v $command")
                .takeIf { it.isNotBlank() }?.let { "$command: $it" }
        }
        val hits = foundPaths + commandHits
        return if (hits.isNotEmpty()) {
            item(
                "Root 权限痕迹", "FAIL", "检测到 Root/提权工具痕迹",
                hits.joinToString("\n"),
                "在 Root 管理器中执行“完整卸载”，恢复原厂 boot/init_boot 镜像后重启；仅隐藏 Root 通常不能恢复完整安全环境。"
            )
        } else item("Root 权限痕迹", "PASS", "未发现常见 su/提权文件")
    }

    private fun rootManagerItem(context: Context): Map<String, Any?> {
        val found = installedPackages(context, rootManagerPackages)
        return if (found.isNotEmpty()) {
            item(
                "Root/隐藏软件", "FAIL", "检测到：${found.joinToString("、")}",
                "安装 Root 管理器通常表示设备曾修改启动镜像或内核。",
                "先在对应管理器中完整卸载 Root/模块，再恢复官方启动镜像并重启；确认无用后卸载管理器 App。"
            )
        } else item("Root/隐藏软件", "PASS", "未发现常见 Root 管理器或隐藏工具")
    }

    private fun magiskFamilyItem(): Map<String, Any?> {
        val paths = listOf(
            "/sbin/.magisk", "/data/adb/magisk", "/data/adb/modules",
            "/data/adb/ksu", "/data/adb/ap", "/data/adb/lspd", "/data/adb/riru",
            "/debug_ramdisk/.magisk"
        ).filter { runCatching { File(it).exists() }.getOrDefault(false) }
        val commands = listOf("magisk", "magiskhide", "resetprop", "ksud", "apd")
            .mapNotNull { name ->
                runCommand("sh", "-c", "command -v $name")
                    .takeIf { it.isNotBlank() }?.let { "$name: $it" }
            }
        val hits = paths + commands
        return if (hits.isNotEmpty()) {
            item(
                "Magisk/KernelSU/APatch", "FAIL", "检测到系统级 Root 框架痕迹",
                hits.joinToString("\n"),
                "禁用并删除全部模块，使用管理器的完整卸载功能；随后刷回与当前系统版本一致的官方 boot/init_boot，重启后再次检测。"
            )
        } else item("Magisk/KernelSU/APatch", "PASS", "未发现常见系统级 Root 框架痕迹")
    }

    private fun hookFrameworkItem(context: Context, maps: String): Map<String, Any?> {
        val packages = installedPackages(context, hookPackages)
        val mapKeywords = listOf(
            "xposed", "lsposed", "edxp", "lspatch", "substrate", "sandhook",
            "yahfa", "epic", "riru", "zygisk", "dexposed", "whale"
        ).filter { maps.contains(it, ignoreCase = true) }
        val classHits = listOf(
            "de.robv.android.xposed.XposedBridge",
            "com.swift.sandhook.SandHook",
            "com.saurik.substrate.MS"
        ).filter { className -> runCatching { Class.forName(className) }.isSuccess }
        val hits = packages + mapKeywords.map { "进程映射: $it" } + classHits.map { "已加载类: $it" }
        return if (hits.isNotEmpty()) {
            item(
                "Hook/注入框架", "FAIL", "检测到可能修改 App 行为的框架",
                hits.distinct().joinToString("\n"),
                "在 LSPosed/Xposed/太极等管理器中取消对喵呜FM的作用域并禁用相关模块；建议完整卸载框架后重启手机。"
            )
        } else item("Hook/注入框架", "PASS", "未发现常见 Xposed/LSPosed/注入框架")
    }

    private fun privilegedToolsItem(context: Context): Map<String, Any?> {
        val found = installedPackages(context, privilegedToolPackages)
        return if (found.isNotEmpty()) {
            item(
                "高权限/修改辅助工具", "WARNING", "检测到可能具备补丁、注入、抓包或高权限能力的工具",
                found.joinToString("\n"),
                "仅安装不代表正在修改 App。请退出并关闭这些工具的 Shizuku、Root、VPN、补丁或注入授权；不再使用时卸载，并重新启动喵呜FM后检测。"
            )
        } else item("高权限/修改辅助工具", "PASS", "未发现已知补丁、抓包或高权限辅助工具")
    }

    private fun fridaItem(maps: String): Map<String, Any?> {
        val keywords = listOf("frida", "gadget", "gum-js-loop")
            .filter { maps.contains(it, ignoreCase = true) }
        val ports = listOf(27042, 27043).filter { localPortOpen(it) }
        val details = keywords.map { "进程映射: $it" } + ports.map { "本机端口: $it" }
        return if (details.isNotEmpty()) {
            item(
                "动态分析工具", "FAIL", "检测到 Frida/Gadget 或常用服务端口",
                details.joinToString("\n"),
                "停止并删除 frida-server、Gadget 和相关启动脚本，强制停止 App 后重启设备；开发调试结束后不要保留注入服务。"
            )
        } else item("动态分析工具", "PASS", "未发现常见 Frida 注入痕迹")
    }

    private fun systemIntegrityItem(): Map<String, Any?> {
        val verifiedBoot = systemProperty("ro.boot.verifiedbootstate").lowercase(Locale.ROOT)
        val vbmetaState = systemProperty("ro.boot.vbmeta.device_state").lowercase(Locale.ROOT)
        val flashLocked = systemProperty("ro.boot.flash.locked")
        val roDebuggable = systemProperty("ro.debuggable")
        val roSecure = systemProperty("ro.secure")
        val selinux = runCommand("getenforce").trim()
        val details = mutableListOf<String>()
        if (verifiedBoot.isNotBlank() && verifiedBoot !in setOf("green")) details += "Verified Boot: $verifiedBoot"
        if (vbmetaState == "unlocked") details += "VBMeta: unlocked"
        if (flashLocked == "0") details += "Bootloader: unlocked"
        if (roDebuggable == "1") details += "ro.debuggable=1"
        if (roSecure == "0") details += "ro.secure=0"
        if (Build.TAGS.orEmpty().contains("test-keys", ignoreCase = true)) details += "Build tags: ${Build.TAGS}"
        if (selinux.equals("Permissive", ignoreCase = true)) details += "SELinux: Permissive"
        return if (details.isNotEmpty()) {
            item(
                "系统完整性", "WARNING", "系统启动验证或安全属性存在异常",
                details.joinToString("\n"),
                "备份数据后恢复官方完整固件。只有在已恢复全官方分区且确认机型流程安全时才重新锁定 Bootloader，错误锁定可能导致无法开机。"
            )
        } else item("系统完整性", "PASS", "启动验证、系统属性和 SELinux 未见明显异常")
    }

    private fun virtualizationItem(context: Context): Map<String, Any?> {
        val packages = installedPackages(context, virtualPackages)
        val appPaths = listOf(context.applicationInfo.sourceDir, context.applicationInfo.dataDir)
            .filter { path ->
                val lower = path.lowercase(Locale.ROOT)
                listOf("virtual", "vmos", "parallel", "dual", "clone", "sandbox").any(lower::contains)
            }
        val details = packages + appPaths.map { "App 路径: $it" }
        return if (details.isNotEmpty()) {
            item(
                "分身/虚拟化环境", "WARNING", "检测到可能的多开、沙箱或虚拟机环境",
                details.distinct().joinToString("\n"),
                "退出分身、沙箱或虚拟机，在系统桌面直接安装并运行官方 App；删除多开空间中的旧副本后重新登录。"
            )
        } else item("分身/虚拟化环境", "PASS", "未发现常见多开或虚拟容器")
    }

    private fun emulatorItem(): Map<String, Any?> {
        val signals = mutableListOf<String>()
        val fingerprint = Build.FINGERPRINT.orEmpty().lowercase(Locale.ROOT)
        val model = Build.MODEL.orEmpty().lowercase(Locale.ROOT)
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        val device = Build.DEVICE.orEmpty().lowercase(Locale.ROOT)
        val product = Build.PRODUCT.orEmpty().lowercase(Locale.ROOT)
        val hardware = Build.HARDWARE.orEmpty().lowercase(Locale.ROOT)
        val board = Build.BOARD.orEmpty().lowercase(Locale.ROOT)
        val host = Build.HOST.orEmpty().lowercase(Locale.ROOT)
        val qemuBoot = systemProperty("ro.boot.qemu").trim()
        val qemuKernel = systemProperty("ro.kernel.qemu").trim()
        if (qemuBoot == "1" || qemuKernel == "1") {
            signals += "QEMU 启动属性：ro.boot.qemu=$qemuBoot，ro.kernel.qemu=$qemuKernel"
        }
        if (fingerprint.startsWith("generic") || fingerprint.contains("vbox") || fingerprint.contains("test-keys")) signals += "fingerprint=${Build.FINGERPRINT}"
        if (model.contains("google_sdk") || model.contains("emulator") || model.contains("android sdk built for")) signals += "model=${Build.MODEL}"
        if (manufacturer.contains("genymotion") || manufacturer.contains("netease") || manufacturer.contains("microvirt") || manufacturer.contains("ldplayer")) signals += "manufacturer=${Build.MANUFACTURER}"
        if (brand.startsWith("generic")) signals += "brand=${Build.BRAND}"
        if (device.startsWith("generic")) signals += "device=${Build.DEVICE}"
        if (product.contains("sdk") || product.contains("emulator")) signals += "product=${Build.PRODUCT}"
        if (hardware.contains("goldfish") || hardware.contains("ranchu") || hardware.contains("vbox") || hardware.contains("nox") || hardware.contains("ttvm")) signals += "hardware=${Build.HARDWARE}"
        if (board.contains("goldfish") || board.contains("android")) signals += "board=${Build.BOARD}"
        if (host.contains("build") && product.contains("vbox")) signals += "host=${Build.HOST}"
        if (File("/dev/qemu_pipe").exists() || File("/dev/qemu_trace").exists() || File("/system/lib/libc_malloc_debug_qemu.so").exists() || File("/sys/qemu_trace").exists()) signals += "QEMU 设备节点/库"
        return if (signals.isNotEmpty()) {
            item(
                "模拟器环境", "WARNING", "当前设备可能是模拟器",
                signals.joinToString("\n"),
                "涉及账号、支付或敏感操作时请改用未 Root 的实体手机；关闭模拟器中的 Root、桥接和调试功能。"
            )
        } else item("模拟器环境", "PASS", "未发现常见模拟器特征")
    }

    private fun installedPackages(context: Context, candidates: Map<String, String>): List<String> =
        candidates.mapNotNull { (packageName, label) ->
            if (isPackageInstalled(context, packageName)) "$label ($packageName)" else null
        }

    @Suppress("DEPRECATION")
    private fun isPackageInstalled(context: Context, packageName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L)
            )
        } else {
            context.packageManager.getApplicationInfo(packageName, 0)
        }
    }.isSuccess

    private fun readProcessMaps(): String = runCatching {
        File("/proc/self/maps").useLines { lines -> lines.take(4096).joinToString("\n") }
    }.getOrDefault("")

    private fun systemProperty(name: String): String = runCommand("/system/bin/getprop", name).trim()

    private fun runCommand(vararg command: String): String = runCatching {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        if (!process.waitFor(800, TimeUnit.MILLISECONDS)) {
            process.destroyForcibly()
            return@runCatching ""
        }
        process.inputStream.bufferedReader().use { it.readText().trim() }
    }.getOrDefault("")

    private fun localPortOpen(port: Int): Boolean = runCatching {
        Socket().use { socket ->
            socket.connect(InetSocketAddress("127.0.0.1", port), 120)
        }
        true
    }.getOrDefault(false)

    private fun vpnReasons(context: Context): List<String> {
        val reasons = linkedSetOf<String>()
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        runCatching {
            val active = manager?.activeNetwork
            val capabilities = active?.let { manager.getNetworkCapabilities(it) }
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                reasons.add("当前活动网络包含 VPN 通道")
            }
        }
        runCatching {
            NetworkInterface.getNetworkInterfaces()?.asSequence()?.forEach { item ->
                val name = item.name.orEmpty().lowercase(Locale.ROOT)
                if (item.isUp && listOf("tun", "tap", "ppp", "pptp", "ipsec", "wg", "utun", "vpn").any(name::contains)) {
                    reasons.add("发现疑似 VPN 网卡：${item.name}")
                }
            }
        }
        return reasons.toList()
    }
}
