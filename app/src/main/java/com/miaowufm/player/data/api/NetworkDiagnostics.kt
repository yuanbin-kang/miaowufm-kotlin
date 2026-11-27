package com.miaowufm.player.data.api

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException

enum class DiagnosticStatus { PASS, WARNING, FAIL, RUNNING }

data class DiagnosticItem(
    val title: String,
    val status: DiagnosticStatus,
    val summary: String,
    val detail: String = "",
    val solution: String = ""
)

data class NetworkDiagnosticReport(
    val baseUrl: String,
    val generatedAt: Long,
    val overall: DiagnosticStatus,
    val conclusion: String,
    val items: List<DiagnosticItem>
)

object NetworkDiagnostics {
    suspend fun run(context: Context, baseUrl: String = RetrofitClient.baseUrl): NetworkDiagnosticReport = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val items = mutableListOf<DiagnosticItem>()
        val normalizedBase = baseUrl.trim().ifBlank { RetrofitClient.API_BASE_URL }.trimEnd('/')
        val uri = runCatching { URI(normalizedBase) }.getOrNull()
        val scheme = uri?.scheme.orEmpty().lowercase()
        val host = uri?.host.orEmpty()
        val port = when {
            uri == null -> -1
            uri.port > 0 -> uri.port
            scheme == "https" -> 443
            else -> 80
        }

        items += activeNetworkItem(appContext)
        items += vpnItem(appContext)
        NetworkEnvironment.proxyDescription()?.let {
            items += DiagnosticItem(
                title = "系统代理",
                status = DiagnosticStatus.WARNING,
                summary = "检测到系统代理",
                detail = "$it。代理可能导致服务端资源被重定向、证书异常或接口超时。",
                solution = "进入系统 Wi-Fi/网络的代理设置并选择“无”；同时关闭抓包、加速器、广告过滤和代理类 App 后重新检测。"
            )
        } ?: run {
            items += DiagnosticItem("系统代理", DiagnosticStatus.PASS, "未检测到系统代理")
        }

        if (uri == null || host.isBlank() || scheme !in setOf("http", "https")) {
            items += DiagnosticItem(
                title = "接口地址",
                status = DiagnosticStatus.FAIL,
                summary = "服务端地址格式无效",
                detail = "当前地址：$normalizedBase",
                solution = "把客户端后端地址改为完整的 http:// 或 https:// 地址，确认域名、端口和路径没有空格或中文符号。"
            )
            return@withContext buildReport(normalizedBase, items)
        }

        val addresses = resolveHost(host)
        items += addresses.item
        if (addresses.addresses.isNotEmpty()) {
            items += tcpItem(host, port)
            items += httpItem("服务端首页", normalizedBase)
            items += httpItem("Health 接口", "$normalizedBase/health")
            items += httpItem("App 控制接口", "$normalizedBase/api/app/control")
            items += dnsPollutionItem(host, addresses.addresses)
        }
        buildReport(normalizedBase, items)
    }

    private fun activeNetworkItem(context: Context): DiagnosticItem {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return DiagnosticItem(
                "本机网络",
                DiagnosticStatus.FAIL,
                "无法读取网络状态",
                solution = "重启 App；仍异常时检查系统是否限制了喵呜FM的网络权限或后台联网权限。"
            )
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            ?: return DiagnosticItem(
                "本机网络",
                DiagnosticStatus.FAIL,
                "当前没有可用网络",
                "请先确认 Wi-Fi/蜂窝网络已连接。",
                "打开 Wi-Fi 或移动数据，关闭飞行模式；连接公共 Wi-Fi 时先在浏览器完成认证。"
            )
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val portal = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        val status = when {
            !hasInternet -> DiagnosticStatus.FAIL
            portal || !validated -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.PASS
        }
        val summary = when {
            !hasInternet -> "系统认为当前网络不可联网"
            portal -> "当前网络可能需要网页认证"
            !validated -> "网络未通过系统联网验证"
            else -> NetworkEnvironment.activeNetworkSummary(context)
        }
        val solution = when {
            !hasInternet -> "切换 Wi-Fi/移动数据，关闭飞行模式并确认系统未禁止本 App 联网。"
            portal -> "打开浏览器访问任意网页完成 Wi-Fi 登录认证，再返回重新检测。"
            !validated -> "切换网络或重启路由器；关闭私人 DNS、代理、VPN和网络过滤工具后重试。"
            else -> ""
        }
        return DiagnosticItem("本机网络", status, summary, solution = solution)
    }

    private fun vpnItem(context: Context): DiagnosticItem {
        val reasons = NetworkEnvironment.vpnReasons(context)
        return if (reasons.isEmpty()) {
            DiagnosticItem("VPN 检测", DiagnosticStatus.PASS, "未检测到 VPN")
        } else {
            DiagnosticItem(
                "VPN 检测",
                DiagnosticStatus.FAIL,
                "检测到 VPN，请关闭 VPN 后重试",
                reasons.joinToString("\n"),
                "关闭系统 VPN、加速器、代理、抓包、广告过滤或基于 VPN 的防火墙；确认状态栏 VPN 图标消失后重新检测。"
            )
        }
    }

    private data class ResolveResult(val item: DiagnosticItem, val addresses: List<InetAddress>)

    private fun resolveHost(host: String): ResolveResult {
        val start = System.currentTimeMillis()
        return try {
            val addresses = InetAddress.getAllByName(host).toList()
            val cost = System.currentTimeMillis() - start
            ResolveResult(
                DiagnosticItem("DNS 解析", DiagnosticStatus.PASS, "解析成功，用时 ${cost}ms", addresses.joinToString("\n") { it.hostAddress.orEmpty() }),
                addresses
            )
        } catch (e: UnknownHostException) {
            ResolveResult(
                DiagnosticItem(
                    "DNS 解析",
                    DiagnosticStatus.FAIL,
                    "域名解析失败",
                    "可能是 DNS 污染、运营商劫持、私有域名不可达或服务端域名未生效：${e.message}",
                    "先切换 Wi-Fi/移动数据；把私人 DNS 改为自动或关闭；服务端管理员检查域名 A/AAAA 记录是否已生效。"
                ),
                emptyList()
            )
        } catch (e: Exception) {
            ResolveResult(
                DiagnosticItem(
                    "DNS 解析",
                    DiagnosticStatus.FAIL,
                    "DNS 检测异常",
                    e.message.orEmpty(),
                    "重启网络和 App，关闭私人 DNS/代理/VPN；仍失败时让服务端管理员核对域名解析。"
                ),
                emptyList()
            )
        }
    }

    private fun dnsPollutionItem(host: String, addresses: List<InetAddress>): DiagnosticItem {
        val suspicious = addresses.filter { it.isAnyLocalAddress || it.isLoopbackAddress || it.isLinkLocalAddress || it.isSiteLocalAddress }
        return if (suspicious.isEmpty()) {
            DiagnosticItem("DNS 污染/劫持", DiagnosticStatus.PASS, "未发现明显异常解析")
        } else {
            DiagnosticItem(
                "DNS 污染/劫持",
                DiagnosticStatus.WARNING,
                "解析到了内网/本机地址，疑似 DNS 污染或劫持",
                "域名：$host\n异常地址：${suspicious.joinToString { it.hostAddress.orEmpty() }}",
                "关闭代理、私人 DNS 和网络过滤工具并切换网络；服务端管理员核对域名解析，确认没有误指向 127.0.0.1 或局域网地址。"
            )
        }
    }

    private fun tcpItem(host: String, port: Int): DiagnosticItem {
        if (port <= 0) {
            return DiagnosticItem(
                "端口连通",
                DiagnosticStatus.FAIL,
                "端口无效",
                solution = "检查后端地址中的端口，HTTP 默认 80，HTTPS 默认 443；自定义端口必须为 1–65535。"
            )
        }
        val start = System.currentTimeMillis()
        return try {
            Socket().use { socket -> socket.connect(InetSocketAddress(host, port), 2500) }
            DiagnosticItem("端口连通", DiagnosticStatus.PASS, "端口 $port 已开放，用时 ${System.currentTimeMillis() - start}ms")
        } catch (e: Exception) {
            DiagnosticItem(
                "端口连通",
                DiagnosticStatus.FAIL,
                "端口 $port 连接失败",
                "可能是服务端端口未开放、防火墙/宝塔安全组未放行、服务未启动或本机网络被拦截：${e.message}",
                "用户先切换网络并关闭代理/VPN；服务端管理员检查 PHP/Web 服务是否运行，并在宝塔防火墙、云安全组和系统防火墙放行端口 $port。"
            )
        }
    }

    private fun httpItem(title: String, url: String): DiagnosticItem {
        val client = OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .writeTimeout(3, TimeUnit.SECONDS)
            .callTimeout(8, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
        val start = System.currentTimeMillis()
        return try {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
                val code = response.code
                val cost = System.currentTimeMillis() - start
                val status = when {
                    code in 200..399 -> DiagnosticStatus.PASS
                    code == 401 || code == 403 || code == 404 -> DiagnosticStatus.WARNING
                    else -> DiagnosticStatus.FAIL
                }
                val summary = when (code) {
                    404 -> "HTTP 404：路径不存在或伪静态/接口未部署"
                    401, 403 -> "HTTP $code：服务可达，但需要鉴权或被拒绝"
                    in 500..599 -> "HTTP $code：服务端内部错误"
                    else -> "HTTP $code，用时 ${cost}ms"
                }
                val solution = when (code) {
                    404 -> "服务端管理员检查网站运行目录、index.php、伪静态规则和接口路由是否完整部署。"
                    401, 403 -> "确认客户端与服务端密钥/会话配置一致；检查 WAF、防盗链、访问规则和 IP 黑名单。"
                    in 500..599 -> "服务端管理员查看 PHP/Web 错误日志，检查数据库、文件权限、PHP 扩展和运行配置。"
                    in 400..499 -> "核对接口地址和请求规则；检查反向代理、WAF、跨域与访问限制。"
                    else -> ""
                }
                DiagnosticItem(title, status, summary, "请求地址：$url", solution)
            }
        } catch (e: SSLHandshakeException) {
            DiagnosticItem(
                title,
                DiagnosticStatus.FAIL,
                "HTTPS 证书握手失败",
                "可能是证书过期、域名不匹配、中间人代理或系统时间错误：${e.message}",
                "校准手机日期时间并关闭代理/抓包；服务端管理员更新完整证书链，确认域名与证书一致且未过期。"
            )
        } catch (e: IOException) {
            DiagnosticItem(
                title,
                DiagnosticStatus.FAIL,
                "请求失败或超时",
                "地址：$url\n原因：${e.message.orEmpty()}",
                "切换网络并关闭代理/VPN后重试；服务端管理员检查端口、反向代理、PHP进程和上游接口是否超时。"
            )
        } catch (e: Exception) {
            DiagnosticItem(
                title,
                DiagnosticStatus.FAIL,
                "检测异常",
                "地址：$url\n原因：${e.message.orEmpty()}",
                "重启 App 后重新检测；仍异常时保留本项详情并交给服务端管理员排查。"
            )
        }
    }

    private fun buildReport(baseUrl: String, items: List<DiagnosticItem>): NetworkDiagnosticReport {
        val overall = when {
            items.any { it.status == DiagnosticStatus.FAIL } -> DiagnosticStatus.FAIL
            items.any { it.status == DiagnosticStatus.WARNING } -> DiagnosticStatus.WARNING
            else -> DiagnosticStatus.PASS
        }
        val conclusion = when {
            items.any { it.title == "VPN 检测" && it.status == DiagnosticStatus.FAIL } -> "检测到 VPN：请关闭 VPN 后重试。"
            items.any { it.title == "端口连通" && it.status == DiagnosticStatus.FAIL } -> "服务端端口不可达：优先检查端口、安全组、防火墙和服务进程。"
            items.any { it.title == "DNS 解析" && it.status == DiagnosticStatus.FAIL } -> "DNS 解析失败：优先切换网络或 DNS，并检查域名解析是否生效。"
            items.any { it.summary.contains("404") } -> "服务端可达但接口路径异常：检查后端部署目录、伪静态和接口文件。"
            overall == DiagnosticStatus.PASS -> "网络和服务端基础接口均正常。"
            else -> "检测到部分异常，请按失败/警告项中的解决方案逐项处理。"
        }
        return NetworkDiagnosticReport(
            baseUrl = baseUrl,
            generatedAt = System.currentTimeMillis(),
            overall = overall,
            conclusion = conclusion,
            items = items
        )
    }
}
