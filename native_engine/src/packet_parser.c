#include "packet_parser.h"
#include <string.h>

static inline uint16_t read_be16(const uint8_t *p) {
    return (uint16_t)(((uint16_t)p[0] << 8) | (uint16_t)p[1]);
}

static inline void write_be16(uint8_t *p, uint16_t v) {
    p[0] = (uint8_t)((v >> 8) & 0xFF);
    p[1] = (uint8_t)(v & 0xFF);
}

static bool extract_qname(
    const uint8_t *dns,
    size_t dns_len,
    size_t *cursor,
    char out_qname[DNSGUARD_MAX_QNAME]
) {
    size_t pos = *cursor;
    size_t out_pos = 0;
    int jumps = 0;
    size_t end_cursor = 0;

    while (pos < dns_len && jumps < 16) {
        uint8_t len = dns[pos];
        if (len == 0) {
            if (jumps == 0) {
                end_cursor = pos + 1;
            }
            break;
        }
        if ((len & 0xC0) == 0xC0) {
            if (pos + 1 >= dns_len) return false;
            if (jumps == 0) {
                end_cursor = pos + 2;
            }
            uint16_t ptr = (uint16_t)(((len & 0x3F) << 8) | dns[pos + 1]);
            if (ptr >= dns_len) return false;
            pos = ptr;
            jumps++;
            continue;
        }
        pos++;
        if (pos + len > dns_len) return false;
        if (out_pos > 0) {
            if (out_pos + 1 >= DNSGUARD_MAX_QNAME) return false;
            out_qname[out_pos++] = '.';
        }
        if (out_pos + len >= DNSGUARD_MAX_QNAME) return false;
        for (uint8_t i = 0; i < len; ++i) {
            uint8_t c = dns[pos + i];
            if (c >= 'A' && c <= 'Z') c = (uint8_t)(c + 32);
            out_qname[out_pos++] = (char)c;
        }
        pos += len;
    }

    if (out_pos == 0 || end_cursor == 0) return false;
    out_qname[out_pos] = '\0';
    *cursor = end_cursor;
    return true;
}

bool dnsguard_parse_dns_packet(
    const uint8_t *frame,
    size_t frame_len,
    dnsguard_packet_view_t *out_view
) {
    if (!frame || !out_view || frame_len < 28) return false;
    memset(out_view, 0, sizeof(*out_view));

    uint8_t version = (frame[0] >> 4) & 0x0F;
    out_view->ip_version = version;

    size_t l4_offset = 0;
    if (version == 4) {
        uint16_t ihl = (uint16_t)((frame[0] & 0x0F) * 4);
        if (ihl < 20 || frame_len < (size_t)ihl + 8) return false;
        out_view->ip_header_len = ihl;
        out_view->protocol = frame[9];
        memcpy(out_view->src_ip, frame + 12, 4);
        memcpy(out_view->dst_ip, frame + 16, 4);
        l4_offset = ihl;
    } else if (version == 6) {
        if (frame_len < 48) return false;
        out_view->ip_header_len = 40;
        out_view->protocol = frame[6];
        memcpy(out_view->src_ip, frame + 8, 16);
        memcpy(out_view->dst_ip, frame + 24, 16);
        l4_offset = 40;
    } else {
        return false;
    }

    if (out_view->protocol != 17) return false; // UDP only

    const uint8_t *udp = frame + l4_offset;
    out_view->src_port = read_be16(udp);
    out_view->dst_port = read_be16(udp + 2);
    uint16_t udp_len = read_be16(udp + 4);
    if (udp_len < 20 || l4_offset + udp_len > frame_len) return false;

    size_t dns_offset = l4_offset + 8;
    size_t dns_len = udp_len - 8;
    if (dns_len < 12) return false;

    const uint8_t *dns = frame + dns_offset;
    out_view->dns_payload_offset = dns_offset;
    out_view->dns_payload_len = dns_len;
    out_view->dns_tx_id = read_be16(dns);
    out_view->dns_flags = read_be16(dns + 2);

    uint16_t qdcount = read_be16(dns + 4);
    if (qdcount == 0) return false;

    size_t cursor = 12;
    if (!extract_qname(dns, dns_len, &cursor, out_view->qname)) return false;
    if (cursor + 4 > dns_len) return false;

    out_view->dns_qtype = read_be16(dns + cursor);
    out_view->dns_qclass = read_be16(dns + cursor + 2);
    return true;
}

uint16_t dnsguard_ipv4_checksum(const uint8_t *header, size_t len) {
    uint32_t sum = 0;
    for (size_t i = 0; i + 1 < len; i += 2) {
        sum += read_be16(header + i);
    }
    if (len & 1) {
        sum += ((uint32_t)header[len - 1]) << 8;
    }
    while (sum >> 16) {
        sum = (sum & 0xFFFF) + (sum >> 16);
    }
    return (uint16_t)(~sum & 0xFFFF);
}

uint16_t dnsguard_udp_ipv4_checksum(
    const uint8_t src_ip[4],
    const uint8_t dst_ip[4],
    const uint8_t *udp_segment,
    size_t udp_len
) {
    uint32_t sum = 0;
    sum += read_be16(src_ip) + read_be16(src_ip + 2);
    sum += read_be16(dst_ip) + read_be16(dst_ip + 2);
    sum += 17; // UDP protocol
    sum += (uint32_t)udp_len;

    for (size_t i = 0; i + 1 < udp_len; i += 2) {
        sum += read_be16(udp_segment + i);
    }
    if (udp_len & 1) {
        sum += ((uint32_t)udp_segment[udp_len - 1]) << 8;
    }
    while (sum >> 16) {
        sum = (sum & 0xFFFF) + (sum >> 16);
    }
    uint16_t res = (uint16_t)(~sum & 0xFFFF);
    return res == 0 ? 0xFFFF : res;
}

size_t dnsguard_build_ipv4_udp_reply(
    const dnsguard_packet_view_t *req,
    const uint8_t *dns_response,
    size_t dns_response_len,
    uint8_t *out_packet,
    size_t out_capacity
) {
    if (!req || req->ip_version != 4 || !dns_response || !out_packet) return 0;
    size_t udp_len = 8 + dns_response_len;
    size_t total_len = 20 + udp_len;
    if (total_len > out_capacity || total_len > 65535) return 0;

    memset(out_packet, 0, 20);
    out_packet[0] = 0x45; // IPv4, IHL=5
    write_be16(out_packet + 2, (uint16_t)total_len);
    out_packet[8] = 64;   // TTL
    out_packet[9] = 17;   // UDP
    // Swap src and dst IP
    memcpy(out_packet + 12, req->dst_ip, 4);
    memcpy(out_packet + 16, req->src_ip, 4);
    write_be16(out_packet + 10, dnsguard_ipv4_checksum(out_packet, 20));

    uint8_t *udp = out_packet + 20;
    write_be16(udp, req->dst_port);
    write_be16(udp + 2, req->src_port);
    write_be16(udp + 4, (uint16_t)udp_len);
    write_be16(udp + 6, 0);
    memcpy(udp + 8, dns_response, dns_response_len);
    write_be16(udp + 6, dnsguard_udp_ipv4_checksum(req->dst_ip, req->src_ip, udp, udp_len));

    return total_len;
}
