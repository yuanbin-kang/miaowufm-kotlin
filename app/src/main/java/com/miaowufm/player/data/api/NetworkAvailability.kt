package com.miaowufm.player.data.api

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 本机网络可用性判断与网络恢复通知。
 *
 * 页面首次请求遇到短暂断网时，网络恢复后由 ViewModel 自动补拉数据，
 * 不再要求用户手动下拉刷新。
 */
object NetworkAvailability {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var callbackRegistered = false

    private val _availability = MutableStateFlow(true)
    val availability: StateFlow<Boolean> = _availability.asStateFlow()

    fun initialize(context: Context) {
        appContext = context.applicationContext
        _availability.value = readCurrentAvailability()
        registerNetworkCallback()
    }

    fun hasUsableNetwork(): Boolean {
        val available = readCurrentAvailability()
        _availability.value = available
        return available
    }

    private fun readCurrentAvailability(): Boolean {
        val context = appContext ?: return true
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val network = manager.activeNetwork ?: return false
                val capabilities = manager.getNetworkCapabilities(network) ?: return false
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } else {
                @Suppress("DEPRECATION")
                manager.activeNetworkInfo?.isConnected == true
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun registerNetworkCallback() {
        if (callbackRegistered || Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val context = appContext ?: return
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        synchronized(this) {
            if (callbackRegistered) return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _availability.value = readCurrentAvailability()
                }

                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    _availability.value = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }

                override fun onLost(network: Network) {
                    _availability.value = readCurrentAvailability()
                }
            }
            runCatching { manager.registerDefaultNetworkCallback(callback) }
                .onSuccess { callbackRegistered = true }
        }
    }
}
