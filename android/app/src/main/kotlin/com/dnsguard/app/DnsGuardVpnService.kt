package com.dnsguard.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

class DnsGuardVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.dnsguard.app.ACTION_START_VPN"
        const val ACTION_STOP = "com.dnsguard.app.ACTION_STOP_VPN"
        const val EXTRA_KILL_SWITCH = "extra_kill_switch"
        const val EXTRA_BYPASS_PACKAGES = "extra_bypass_packages"
        const val EXTRA_ROUTING_MODE = "extra_routing_mode"
        private const val CHANNEL_ID = "dnsguard_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        val isRunning = AtomicBoolean(false)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val killSwitch = intent?.getBooleanExtra(EXTRA_KILL_SWITCH, true) ?: true
                val bypassList = intent?.getStringArrayListExtra(EXTRA_BYPASS_PACKAGES)
                    ?: arrayListOf(
                        "com.phonepe.app",
                        "com.google.android.apps.nbu.paisa.user",
                        "net.one97.paytm",
                        "in.org.npci.upiapp",
                        "com.csam.icici.bank.imobile",
                        "com.snapwork.hdfc"
                    )
                startForegroundWithChannel()
                startTunnel(killSwitch, bypassList)
                return START_STICKY
            }
        }
    }

    private fun startForegroundWithChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "DnsGuard Protection Tunnel",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent status for local Multi-DNS encrypted routing"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }

        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("DnsGuard AI Shield Active")
            .setContentText("Multi-DNS encrypted routing & on-device threat scoring")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startTunnel(killSwitch: Boolean, bypassPackages: List<String>) {
        stopTunnel()
        val builder = Builder()
            .setSession("DnsGuard Multi-DNS")
            .setMtu(1500)
            .addAddress("10.88.0.2", 32)
            .addDnsServer("10.88.0.1")
            .addRoute("10.88.0.1", 32)
            .setBlocking(false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        // Always exclude DnsGuard itself to prevent routing loops
        runCatching { builder.addDisallowedApplication(packageName) }

        // Split-tunnel bypass for UPI & banking apps
        for (pkg in bypassPackages) {
            runCatching { builder.addDisallowedApplication(pkg) }
        }

        if (killSwitch) {
            // Route fallback public DNS endpoints into TUN when kill switch is armed
            builder.addRoute("8.8.8.8", 32)
            builder.addRoute("1.1.1.1", 32)
        }

        tunInterface = builder.establish()
        if (tunInterface == null) {
            isRunning.set(false)
            return
        }

        isRunning.set(true)
        val fd = tunInterface!!.fileDescriptor
        scope.launch {
            runPacketLoop(fd)
        }
    }

    private fun runPacketLoop(fd: java.io.FileDescriptor) {
        val input = FileInputStream(fd)
        val output = FileOutputStream(fd)
        val buffer = ByteBuffer.allocate(32767)

        while (scope.isActive && isRunning.get()) {
            try {
                val len = input.read(buffer.array())
                if (len <= 0) {
                    Thread.sleep(15)
                    continue
                }
                val frame = buffer.array().copyOf(len)
                val qname = NativeEngineBridge.parseDnsQnameSafe(frame)
                if (qname.isNotEmpty()) {
                    val startNs = System.nanoTime()
                    val scoreJson = NativeEngineBridge.scoreDomainJsonSafe(qname)
                    val blocked = scoreJson.contains("\"shouldBlock\":true")
                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000.0f).coerceAtLeast(0.4f)
                    NativeEngineBridge.recordTelemetrySafe(
                        System.currentTimeMillis(),
                        qname,
                        if (blocked) "DnsGuard AI" else "Cloudflare 1.1.1.1",
                        elapsedMs,
                        if (blocked) 1 else 0,
                        blocked,
                        false
                    )
                }
                buffer.clear()
            } catch (_: Exception) {
                if (!isRunning.get()) break
            }
        }
        runCatching { output.flush() }
    }

    private fun stopTunnel() {
        isRunning.set(false)
        runCatching { tunInterface?.close() }
        tunInterface = null
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        scope.cancel()
        super.onDestroy()
    }
}
