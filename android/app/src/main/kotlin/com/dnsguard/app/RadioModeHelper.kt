package com.dnsguard.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Non-root Force 5G / Force LTE helper launching Android Phone Info / Radio Info
 * with safe OEM intent fallbacks and honest status reporting.
 */
object RadioModeHelper {

    data class LaunchResult(val launched: Boolean, val method: String, val message: String)

    fun openPhoneRadioInfo(context: Context): LaunchResult {
        val candidates = listOf(
            ComponentName("com.android.phone", "com.android.phone.settings.RadioInfo"),
            ComponentName("com.android.settings", "com.android.settings.RadioInfo")
        )

        for (component in candidates) {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                this.component = component
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) {
                return LaunchResult(true, component.className, "Opened Android Radio Info.")
            }
        }

        // Safe Dialer fallback pre-filled with *#*#4636#*#*
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode("*#*#4636#*#*"))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val dialLaunched = runCatching {
            context.startActivity(dialIntent)
            true
        }.getOrDefault(false)

        return if (dialLaunched) {
            LaunchResult(
                true,
                "ACTION_DIAL",
                "OEM restricted direct RadioInfo. Opened Dialer with *#*#4636#*#* — tap to enter Testing menu."
            )
        } else {
            LaunchResult(
                false,
                "UNSUPPORTED",
                "This device/emulator blocks RadioInfo intents. Open Phone app and dial *#*#4636#*#* manually."
            )
        }
    }
}
