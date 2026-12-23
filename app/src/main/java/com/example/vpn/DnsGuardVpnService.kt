package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.dnsguard.app.NativeEngineBridge
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.nio.ByteBuffer

class DnsGuardVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val EXTRA_KILL_SWITCH = "extra_kill_switch"
        const val EXTRA_BYPASS_PACKAGES = "extra_bypass_packages"
        private const val CHANNEL_ID = "dnsguard_vpn_channel"
        private const val NOTIFICATION_ID = 1001

        private val _running = MutableStateFlow(false)
        val running: StateFlow<Boolean> = _running.asStateFlow()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            stopSelf()
            return START_NOT_STICKY
        }

        val killSwitch = intent?.getBooleanExtra(EXTRA_KILL_SWITCH, true) ?: true
        val bypass = intent?.getStringArrayListExtra(EXTRA_BYPASS_PACKAGES) ?: arrayListOf(
            "com.phonepe.app",
            "com.google.android.apps.nbu.paisa.user",
            "net.one97.paytm",
            "in.org.npci.upiapp"
        )
        startForegroundNotification()
        startTunnel(killSwitch, bypass)
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply { setShowBadge(false) }
            nm.createNotificationChannel(ch)
        }

        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(getString(R.string.vpn_notification_body))
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setContentIntent(pi)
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
        runCatching { builder.addDisallowedApplication(packageName) }
        for (pkg in bypassPackages) {
            runCatching { builder.addDisallowedApplication(pkg) }
        }
        if (killSwitch) {
            builder.addRoute("8.8.8.8", 32)
            builder.addRoute("1.1.1.1", 32)
        }

        tunInterface = builder.establish()
        if (tunInterface == null) {
            _running.value = false
            return
        }
        _running.value = true
        val fd = tunInterface!!.fileDescriptor
        scope.launch {
            val input = FileInputStream(fd)
            val buf = ByteBuffer.allocate(16384)
            while (isActive && _running.value) {
                try {
                    val read = input.read(buf.array())
                    if (read <= 0) {
                        Thread.sleep(25)
                        continue
                    }
                    val frame = buf.array().copyOf(read)
                    val qname = NativeEngineBridge.parseDnsQnameSafe(frame)
                    if (qname.isNotEmpty()) {
                        val t0 = System.nanoTime()
                        val scoreJson = NativeEngineBridge.scoreDomainJsonSafe(qname)
                        val blocked = scoreJson.contains("\"shouldBlock\":true")
                        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000.0f).coerceAtLeast(0.4f)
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
                    buf.clear()
                } catch (_: Exception) {
                    if (!_running.value) break
                }
            }
        }
    }

    private fun stopTunnel() {
        _running.value = false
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
