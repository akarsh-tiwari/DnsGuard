package com.dnsguard.app

import android.app.usage.UsageStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest

class ContextMonitor(private val context: Context) {

    data class NetworkSnapshot(
        val transport: String,
        val isMetered: Boolean,
        val downstreamKbps: Int,
        val upstreamKbps: Int
    )

    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private var callback: ConnectivityManager.NetworkCallback? = null

    fun currentNetwork(): NetworkSnapshot {
        val active = cm?.activeNetwork ?: return NetworkSnapshot("Offline", false, 0, 0)
        val caps = cm.getNetworkCapabilities(active) ?: return NetworkSnapshot("Unknown", false, 0, 0)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G/4G Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other"
        }
        return NetworkSnapshot(
            transport = transport,
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            downstreamKbps = caps.linkDownstreamBandwidthKbps,
            upstreamKbps = caps.linkUpstreamBandwidthKbps
        )
    }

    fun startSwitchGuard(onHandover: (String) -> Unit) {
        stopSwitchGuard()
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onHandover(currentNetwork().transport)
            }
        }
        callback = cb
        runCatching { cm?.registerNetworkCallback(request, cb) }
    }

    fun stopSwitchGuard() {
        callback?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
        callback = null
    }

    fun queryForegroundAppPackage(): String? {
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val end = System.currentTimeMillis()
        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, end - 60_000L * 5, end)
        }.getOrNull() ?: return null
        return stats.maxByOrNull { it.lastTimeUsed }?.packageName
    }
}
