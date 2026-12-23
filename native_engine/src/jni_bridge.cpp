#include <jni.h>
#include <sstream>
#include <string>
#include "packet_parser.h"
#include "ring_buffer_engine.h"

namespace {
dnsguard::TelemetryRingBuffer g_ring_buffer;
dnsguard::FastDomainScorer g_scorer;
} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_dnsguard_app_NativeEngineBridge_nativeParseDnsQname(
    JNIEnv *env,
    jobject /* thiz */,
    jbyteArray frame_bytes
) {
    jsize len = env->GetArrayLength(frame_bytes);
    jbyte *ptr = env->GetByteArrayElements(frame_bytes, nullptr);
    if (!ptr) return env->NewStringUTF("");

    dnsguard_packet_view_t view{};
    bool ok = dnsguard_parse_dns_packet(
        reinterpret_cast<const uint8_t *>(ptr),
        static_cast<size_t>(len),
        &view
    );
    env->ReleaseByteArrayElements(frame_bytes, ptr, JNI_ABORT);
    return env->NewStringUTF(ok ? view.qname : "");
}

JNIEXPORT jstring JNICALL
Java_com_dnsguard_app_NativeEngineBridge_nativeScoreDomainJson(
    JNIEnv *env,
    jobject /* thiz */,
    jstring domain_jstr
) {
    const char *c_domain = env->GetStringUTFChars(domain_jstr, nullptr);
    std::string domain = c_domain ? c_domain : "";
    if (c_domain) env->ReleaseStringUTFChars(domain_jstr, c_domain);

    auto res = g_scorer.score(domain);
    static const char *kLabels[] = {"Safe", "Ad", "Tracker", "Malware/Phishing"};

    std::ostringstream oss;
    oss << "{"
        << "\"label\":\"" << kLabels[static_cast<int>(res.label)] << "\","
        << "\"confidence\":" << res.confidence << ","
        << "\"shouldBlock\":" << (res.should_block ? "true" : "false") << ","
        << "\"inferenceUs\":" << res.inference_us
        << "}";
    return env->NewStringUTF(oss.str().c_str());
}

JNIEXPORT void JNICALL
Java_com_dnsguard_app_NativeEngineBridge_nativeRecordTelemetry(
    JNIEnv *env,
    jobject /* thiz */,
    jlong timestamp_ms,
    jstring domain_jstr,
    jstring resolver_jstr,
    jfloat latency_ms,
    jint threat_class,
    jboolean blocked,
    jboolean cache_hit
) {
    const char *d = env->GetStringUTFChars(domain_jstr, nullptr);
    const char *r = env->GetStringUTFChars(resolver_jstr, nullptr);

    dnsguard::DnsTelemetryEvent ev{
        static_cast<uint64_t>(timestamp_ms),
        d ? d : "",
        r ? r : "",
        latency_ms,
        static_cast<dnsguard::ThreatClass>(threat_class & 0x03),
        blocked == JNI_TRUE,
        cache_hit == JNI_TRUE,
    };
    g_ring_buffer.push(ev);

    if (d) env->ReleaseStringUTFChars(domain_jstr, d);
    if (r) env->ReleaseStringUTFChars(resolver_jstr, r);
}

JNIEXPORT jstring JNICALL
Java_com_dnsguard_app_NativeEngineBridge_nativeGetTelemetrySnapshotJson(
    JNIEnv *env,
    jobject /* thiz */,
    jint max_items
) {
    auto items = g_ring_buffer.snapshot(static_cast<size_t>(max_items > 0 ? max_items : 50));
    std::ostringstream oss;
    oss << "{"
        << "\"totalQueries\":" << g_ring_buffer.total_queries() << ","
        << "\"totalBlocked\":" << g_ring_buffer.total_blocked() << ","
        << "\"events\":[";
    for (size_t i = 0; i < items.size(); ++i) {
        if (i > 0) oss << ",";
        oss << "{"
            << "\"ts\":" << items[i].timestamp_ms << ","
            << "\"domain\":\"" << items[i].domain << "\","
            << "\"resolver\":\"" << items[i].resolver_id << "\","
            << "\"latencyMs\":" << items[i].latency_ms << ","
            << "\"blocked\":" << (items[i].blocked ? "true" : "false") << ","
            << "\"cacheHit\":" << (items[i].cache_hit ? "true" : "false")
            << "}";
    }
    oss << "]}";
    return env->NewStringUTF(oss.str().c_str());
}

} // extern "C"
