package com.dnsguard.app

object NativeEngineBridge {
    private var nativeLoaded = false

    init {
        nativeLoaded = runCatching {
            System.loadLibrary("dnsguard_native")
            true
        }.getOrDefault(false)
    }

    external fun nativeParseDnsQname(frameBytes: ByteArray): String
    external fun nativeScoreDomainJson(domain: String): String
    external fun nativeRecordTelemetry(
        timestampMs: Long,
        domain: String,
        resolver: String,
        latencyMs: Float,
        threatClass: Int,
        blocked: Boolean,
        cacheHit: Boolean
    )
    external fun nativeGetTelemetrySnapshotJson(maxItems: Int): String

    fun parseDnsQnameSafe(frame: ByteArray): String =
        if (nativeLoaded) runCatching { nativeParseDnsQname(frame) }.getOrDefault("") else ""

    fun scoreDomainJsonSafe(domain: String): String =
        if (nativeLoaded) {
            runCatching { nativeScoreDomainJson(domain) }.getOrDefault("{\"label\":\"Safe\",\"shouldBlock\":false}")
        } else {
            "{\"label\":\"Safe\",\"shouldBlock\":false}"
        }

    fun recordTelemetrySafe(
        ts: Long,
        domain: String,
        resolver: String,
        latencyMs: Float,
        threatClass: Int,
        blocked: Boolean,
        cacheHit: Boolean
    ) {
        if (nativeLoaded) {
            runCatching {
                nativeRecordTelemetry(ts, domain, resolver, latencyMs, threatClass, blocked, cacheHit)
            }
        }
    }
}
