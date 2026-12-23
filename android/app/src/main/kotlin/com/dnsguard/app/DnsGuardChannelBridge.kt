package com.dnsguard.app

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.util.concurrent.Executors

class DnsGuardChannelBridge(
    private val activity: Activity,
    messenger: BinaryMessenger
) : MethodChannel.MethodCallHandler, EventChannel.StreamHandler {

    companion object {
        const val METHOD_CHANNEL = "com.dnsguard.app/engine"
        const val EVENT_CHANNEL = "com.dnsguard.app/telemetry"
        const val VPN_REQUEST_CODE = 4636
    }

    private val methodChannel = MethodChannel(messenger, METHOD_CHANNEL)
    private val eventChannel = EventChannel(messenger, EVENT_CHANNEL)
    private val executor = Executors.newSingleThreadExecutor()
    private val contextMonitor = ContextMonitor(activity)
    private val priorityQueue = PacketPriorityQueueHelper()
    private var eventSink: EventChannel.EventSink? = null
    private var pendingVpnArgs: Map<String, Any?>? = null
    private var pendingVpnResult: MethodChannel.Result? = null

    init {
        methodChannel.setMethodCallHandler(this)
        eventChannel.setStreamHandler(this)
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "startVpn" -> {
                val consent = VpnService.prepare(activity)
                @Suppress("UNCHECKED_CAST")
                val args = call.arguments as? Map<String, Any?> ?: emptyMap()
                if (consent != null) {
                    pendingVpnArgs = args
                    pendingVpnResult = result
                    activity.startActivityForResult(consent, VPN_REQUEST_CODE)
                } else {
                    launchVpnService(args)
                    result.success(true)
                }
            }
            "stopVpn" -> {
                val intent = Intent(activity, DnsGuardVpnService::class.java).apply {
                    action = DnsGuardVpnService.ACTION_STOP
                }
                activity.startService(intent)
                result.success(true)
            }
            "openRadioInfo" -> {
                val res = RadioModeHelper.openPhoneRadioInfo(activity)
                result.success(mapOf("launched" to res.launched, "method" to res.method, "message" to res.message))
            }
            "getSimTelemetry" -> {
                val sims = SimTelephonyHelper.getActiveSimSnapshots(activity)
                val net = contextMonitor.currentNetwork()
                result.success(mapOf("transport" to net.transport, "simCount" to sims.size))
            }
            "checkPublicIp" -> {
                executor.execute {
                    val ips = PublicIpChecker.fetchPublicIps()
                    activity.runOnUiThread { result.success(ips) }
                }
            }
            "encryptBackup" -> {
                val payload = call.argument<String>("payload") ?: ""
                val pass = call.argument<String>("passphrase") ?: ""
                runCatching { EncryptedBackupHelper.encryptWithPassphrase(payload, pass) }
                    .onSuccess { result.success(it) }
                    .onFailure { result.error("CRYPTO_ERR", it.message, null) }
            }
            "decryptBackup" -> {
                val payload = call.argument<String>("payload") ?: ""
                val pass = call.argument<String>("passphrase") ?: ""
                runCatching { EncryptedBackupHelper.decryptWithPassphrase(payload, pass) }
                    .onSuccess { result.success(it) }
                    .onFailure { result.error("CRYPTO_ERR", it.message, null) }
            }
            "setAppPriority" -> {
                val pkg = call.argument<String>("packageName") ?: ""
                val mode = call.argument<String>("priority") ?: "standard"
                val weakSignal = call.argument<Boolean>("weakSignal") ?: false
                val cls = when (mode.lowercase()) {
                    "priority", "foreground_priority" -> PacketPriorityQueueHelper.PriorityClass.FOREGROUND_PRIORITY
                    "throttle", "throttled", "background_throttled" -> PacketPriorityQueueHelper.PriorityClass.BACKGROUND_THROTTLED
                    else -> PacketPriorityQueueHelper.PriorityClass.STANDARD
                }
                priorityQueue.setPriority(pkg, cls)
                result.success(
                    mapOf(
                        "packageName" to pkg,
                        "priority" to cls.name,
                        "pacingDelayMs" to priorityQueue.computePacingDelayMs(pkg, weakSignal)
                    )
                )
            }
            "getAppPriorities" -> {
                val snap = priorityQueue.snapshot().mapValues { it.value.name }
                result.success(snap)
            }
            "scoreDomainNative" -> {
                val domain = call.argument<String>("domain") ?: ""
                result.success(NativeEngineBridge.scoreDomainJsonSafe(domain))
            }
            "getNativeTelemetry" -> {
                val maxItems = call.argument<Int>("maxItems") ?: 50
                result.success(NativeEngineBridge.getTelemetrySnapshotJsonSafe(maxItems))
            }
            else -> result.notImplemented()
        }
    }

    fun onActivityResult(requestCode: Int, resultCode: Int) {
        if (requestCode == VPN_REQUEST_CODE) {
            if (resultCode == Activity.RESULT_OK) {
                launchVpnService(pendingVpnArgs ?: emptyMap())
                pendingVpnResult?.success(true)
            } else {
                pendingVpnResult?.success(false)
            }
            pendingVpnArgs = null
            pendingVpnResult = null
        }
    }

    private fun launchVpnService(args: Map<String, Any?>) {
        val intent = Intent(activity, DnsGuardVpnService::class.java).apply {
            action = DnsGuardVpnService.ACTION_START
            putExtra(DnsGuardVpnService.EXTRA_KILL_SWITCH, (args["killSwitch"] as? Boolean) ?: true)
            putExtra(DnsGuardVpnService.EXTRA_ROUTING_MODE, (args["routingMode"] as? String) ?: "parallelRace")
            @Suppress("UNCHECKED_CAST")
            val bypass = (args["bypassedPackages"] as? List<String>)?.let { ArrayList(it) }
            if (bypass != null) {
                putStringArrayListExtra(DnsGuardVpnService.EXTRA_BYPASS_PACKAGES, bypass)
            }
        }
        activity.startForegroundService(intent)
    }

    override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
        eventSink = events
        contextMonitor.startSwitchGuard { transport ->
            activity.runOnUiThread {
                eventSink?.success(mapOf("event" to "handover", "transport" to transport))
            }
        }
    }

    override fun onCancel(arguments: Any?) {
        contextMonitor.stopSwitchGuard()
        eventSink = null
    }
}
