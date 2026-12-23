#ifndef DNSGUARD_PACKET_PARSER_H
#define DNSGUARD_PACKET_PARSER_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define DNSGUARD_MAX_QNAME 256

typedef struct {
    uint8_t  ip_version;       // 4 or 6
    uint8_t  protocol;         // 17 = UDP, 6 = TCP
    uint16_t ip_header_len;
    uint16_t src_port;
    uint16_t dst_port;
    uint16_t dns_tx_id;
    uint16_t dns_flags;
    uint16_t dns_qtype;
    uint16_t dns_qclass;
    size_t   dns_payload_offset;
    size_t   dns_payload_len;
    char     qname[DNSGUARD_MAX_QNAME];
    uint8_t  src_ip[16];
    uint8_t  dst_ip[16];
} dnsguard_packet_view_t;

/**
 * Zero-copy parse of raw IPv4/IPv6 TUN frame containing a UDP DNS query (port 53).
 * Returns true if a valid DNS question was extracted into `out_view`.
 */
bool dnsguard_parse_dns_packet(
    const uint8_t *frame,
    size_t frame_len,
    dnsguard_packet_view_t *out_view
);

/**
 * Computes RFC 1071 one's-complement checksum for IPv4 headers.
 */
uint16_t dnsguard_ipv4_checksum(const uint8_t *header, size_t len);

/**
 * Computes IPv4 UDP checksum (pseudo-header + UDP header + payload).
 */
uint16_t dnsguard_udp_ipv4_checksum(
    const uint8_t src_ip[4],
    const uint8_t dst_ip[4],
    const uint8_t *udp_segment,
    size_t udp_len
);

/**
 * Wraps a raw DNS wire response back into a reply IPv4/UDP packet for writing to TUN fd.
 * Returns total bytes written to `out_packet`, or 0 on error.
 */
size_t dnsguard_build_ipv4_udp_reply(
    const dnsguard_packet_view_t *req,
    const uint8_t *dns_response,
    size_t dns_response_len,
    uint8_t *out_packet,
    size_t out_capacity
);

#ifdef __cplusplus
}
#endif

#endif // DNSGUARD_PACKET_PARSER_H
