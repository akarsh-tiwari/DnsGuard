#include <cstdio>
#include <cstdlib>
#include <cstring>
#include "packet_parser.h"
#include "ring_buffer_engine.h"

static void require_true(bool cond, const char *msg) {
    if (!cond) {
        std::fprintf(stderr, "ASSERT FAILED: %s\n", msg);
        std::exit(1);
    }
}

int main() {
    const uint8_t dns_query[] = {
        0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        3, 'a', 'd', 's',
        11, 'd', 'o', 'u', 'b', 'l', 'e', 'c', 'l', 'i', 'c', 'k',
        3, 'n', 'e', 't', 0,
        0x00, 0x01, 0x00, 0x01
    };
    const uint16_t udp_len = static_cast<uint16_t>(8 + sizeof(dns_query));
    const uint16_t total_len = static_cast<uint16_t>(20 + udp_len);
    uint8_t frame[128] = {0};
    frame[0] = 0x45;
    frame[2] = static_cast<uint8_t>(total_len >> 8);
    frame[3] = static_cast<uint8_t>(total_len & 0xFF);
    frame[8] = 64;
    frame[9] = 17;
    frame[12] = 10; frame[13] = 88; frame[14] = 0; frame[15] = 2;
    frame[16] = 10; frame[17] = 88; frame[18] = 0; frame[19] = 1;
    uint16_t ip_csum = dnsguard_ipv4_checksum(frame, 20);
    frame[10] = static_cast<uint8_t>(ip_csum >> 8);
    frame[11] = static_cast<uint8_t>(ip_csum & 0xFF);
    require_true(dnsguard_ipv4_checksum(frame, 20) == 0, "ipv4 checksum valid");

    frame[20] = 0xD4; frame[21] = 0x31;
    frame[22] = 0x00; frame[23] = 53;
    frame[24] = static_cast<uint8_t>(udp_len >> 8);
    frame[25] = static_cast<uint8_t>(udp_len & 0xFF);
    std::memcpy(frame + 28, dns_query, sizeof(dns_query));

    dnsguard_packet_view_t view{};
    require_true(dnsguard_parse_dns_packet(frame, total_len, &view), "parse dns packet");
    require_true(view.ip_version == 4 && view.dst_port == 53 && view.dns_tx_id == 0x1234, "packet metadata");
    require_true(std::strcmp(view.qname, "ads.doubleclick.net") == 0, "extracted qname");

    uint8_t reply[256] = {0};
    size_t reply_len = dnsguard_build_ipv4_udp_reply(&view, dns_query, sizeof(dns_query), reply, sizeof(reply));
    require_true(reply_len == total_len, "reply length");
    require_true(dnsguard_ipv4_checksum(reply, 20) == 0, "reply ipv4 checksum");

    dnsguard::FastDomainScorer scorer;
    auto safe = scorer.score("api.github.com");
    require_true(safe.label == dnsguard::ThreatClass::Safe && !safe.should_block, "safe score");
    auto ad = scorer.score("ads.doubleclick.net");
    require_true(ad.label == dnsguard::ThreatClass::Ad && ad.should_block, "ad score");
    auto phish = scorer.score("hdfc-kyc-update-verify.tk");
    require_true(phish.label == dnsguard::ThreatClass::MalwarePhishing && phish.should_block, "phish score");
    require_true(phish.inference_us < 1000.0, "sub-millisecond inference");

    dnsguard::TelemetryRingBuffer rb;
    rb.push({1000ULL, "ads.doubleclick.net", "DnsGuard AI", 0.4f, dnsguard::ThreatClass::Ad, true, false});
    require_true(rb.total_queries() == 1 && rb.total_blocked() == 1, "ring buffer totals");
    auto snap = rb.snapshot(10);
    require_true(snap.size() == 1 && snap[0].domain == "ads.doubleclick.net", "ring buffer snapshot");

    std::printf("native_engine_test PASSED (parse=%s, phish_us=%.1f)\n", view.qname, phish.inference_us);
    return 0;
}
