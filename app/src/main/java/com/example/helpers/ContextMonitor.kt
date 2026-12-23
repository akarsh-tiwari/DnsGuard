package com.example.helpers

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri

data class NetworkTransportInfo(
    val transport: String,
    val isMetered: Boolean,
    val downKbps: Int
)

class ContextMonitor(private val context: Context) {
    fun currentTransport(): NetworkTransportInfo {
        val cm = context.getSystemService(ConnectivityManager::class.java)
            ?: return NetworkTransportInfo("Offline", false, 0)
        val active = cm.activeNetwork ?: return NetworkTransportInfo("Offline", false, 0)
        val caps = cm.getNetworkCapabilities(active) ?: return NetworkTransportInfo("Unknown", false, 0)
        val label = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "5G/4G Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Network"
        }
        return NetworkTransportInfo(
            transport = label,
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            downKbps = caps.linkDownstreamBandwidthKbps
        )
    }
}

object RadioModeHelper {
    data class LaunchOutcome(val launched: Boolean, val message: String)

    fun openPhoneRadioInfo(context: Context): LaunchOutcome {
        val targets = listOf(
            ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"),
            ComponentName("com.android.settings", "com.android.settings.RadioInfo")
        )
        for (c in targets) {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                component = c
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return LaunchOutcome(true, "Opened Android Radio Info (${c.className}).")
            }
        }
        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode("*#*#4636#*#*"))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (runCatching { context.startActivity(dial); true }.getOrDefault(false)) {
            LaunchOutcome(true, "OEM blocked direct RadioInfo; opened Dialer with *#*#4636#*#*.")
        } else {
            LaunchOutcome(false, "Dial *#*#4636#*#* manually in the Phone app (OEM/emulator restricted).")
        }
    }
}
