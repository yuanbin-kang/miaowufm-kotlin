package com.miaowufm.player.web

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

data class LanWebStatus(
    val running: Boolean = false,
    val starting: Boolean = false,
    val port: Int = LanWebService.DEFAULT_PORT,
    val addresses: List<String> = emptyList(),
    val pairingUrl: String? = null,
    val error: String? = null
)

object LanWebStatusStore {
    private const val PREFS = "miaowu_lan_web"
    private const val PORT = "port"
    private val _state = MutableStateFlow(LanWebStatus())
    val state: StateFlow<LanWebStatus> = _state.asStateFlow()

    fun readPort(context: Context): Int = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getInt(PORT, LanWebService.DEFAULT_PORT)
        .coerceIn(1024, 65535)

    fun savePort(context: Context, port: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(PORT, port).apply()
    }

    internal fun starting(port: Int) { _state.value = LanWebStatus(starting = true, port = port) }

    internal fun running(port: Int, pairingToken: String, context: Context) {
        val addresses = localIpv4Addresses(context)
        val first = addresses.firstOrNull()
        _state.value = LanWebStatus(
            running = true,
            port = port,
            addresses = addresses,
            pairingUrl = first?.let { "http://$it:$port/?pair=$pairingToken" }
        )
    }

    internal fun stopped(error: String? = null, port: Int = _state.value.port) {
        _state.value = LanWebStatus(port = port, error = error)
    }

    fun refreshAddresses(context: Context) {
        val current = _state.value
        if (!current.running) return
        val addresses = localIpv4Addresses(context)
        val token = current.pairingUrl?.substringAfter("pair=", "")?.takeIf { it.isNotBlank() }
        _state.value = current.copy(
            addresses = addresses,
            pairingUrl = addresses.firstOrNull()?.let { "http://$it:${current.port}/?pair=$token" }
        )
    }

    private fun localIpv4Addresses(context: Context): List<String> {
        val result = linkedSetOf<String>()
        val cm = context.getSystemService(ConnectivityManager::class.java)
        if (Build.VERSION.SDK_INT >= 23) {
            cm?.allNetworks.orEmpty().forEach { network ->
                val caps = cm?.getNetworkCapabilities(network)
                if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true &&
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) != true
                ) return@forEach
                cm.getLinkProperties(network)?.collectIpv4(result)
            }
        }
        if (result.isEmpty()) {
            runCatching {
                NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().forEach { network ->
                    if (!network.isUp || network.isLoopback) return@forEach
                    network.inetAddresses.toList().forEach { address ->
                        if (address is Inet4Address && !address.isLoopbackAddress) result += address.hostAddress.orEmpty()
                    }
                }
            }
        }
        return result.filter { it.isNotBlank() }.sorted()
    }

    private fun LinkProperties.collectIpv4(target: MutableSet<String>) {
        linkAddresses.map { it.address }.filterIsInstance<Inet4Address>()
            .filterNot { it.isLoopbackAddress }
            .mapNotNull { it.hostAddress }
            .forEach(target::add)
    }
}
