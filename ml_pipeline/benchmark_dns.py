#!/usr/bin/env python3
"""
DnsGuard v1.0.0 — Multi-DNS Resolver Latency & Failover Benchmark
Tests DoH JSON / RFC8484 endpoints across the DnsGuard preset pool.
"""

from __future__ import annotations

import asyncio
import statistics
import time
from typing import Dict, List, Tuple

import httpx

RESOLVERS: Dict[str, str] = {
    "Cloudflare 1.1.1.1": "https://cloudflare-dns.com/dns-query",
    "Cloudflare Security": "https://security.cloudflare-dns.com/dns-query",
    "AdGuard DNS": "https://dns.adguard-dns.com/dns-query",
    "Quad9": "https://dns.quad9.net:5053/dns-query",
    "Control D Free": "https://freedns.controld.com/p2",
    "Google Public DNS": "https://dns.google/dns-query",
    "CleanBrowsing Security": "https://doh.cleanbrowsing.org/doh/security-filter/",
    "DNS4EU": "https://noads.joindns4.eu/dns-query",
    "DNS.SB": "https://doh.dns.sb/dns-query",
}

TEST_DOMAINS = ["github.com", "cloudflare.com", "wikipedia.org", "developer.android.com"]


async def probe_resolver(client: httpx.AsyncClient, name: str, url: str) -> Tuple[str, float, float, int]:
    latencies: List[float] = []
    success = 0
    for domain in TEST_DOMAINS:
        start = time.perf_counter()
        try:
            resp = await client.get(
                url,
                params={"name": domain, "type": "A"},
                headers={"accept": "application/dns-json"},
                timeout=3.5,
            )
            if resp.status_code == 200:
                latencies.append((time.perf_counter() - start) * 1000.0)
                success += 1
        except Exception:
            pass

    if not latencies:
        return (name, 999.0, 999.0, 0)
    return (name, statistics.mean(latencies), min(latencies), success)


async def run_benchmark() -> None:
    print("DnsGuard v1.0.0 — Racing Multi-DNS Pool...\n")
    async with httpx.AsyncClient(http2=True) as client:
        tasks = [probe_resolver(client, name, url) for name, url in RESOLVERS.items()]
        results = await asyncio.gather(*tasks)

    results.sort(key=lambda r: r[1])
    print(f"{'Resolver':<26} {'Avg (ms)':>10} {'Min (ms)':>10} {'OK':>6}")
    print("-" * 56)
    for name, avg_ms, min_ms, ok in results:
        print(f"{name:<26} {avg_ms:>10.1f} {min_ms:>10.1f} {ok:>3}/{len(TEST_DOMAINS)}")


if __name__ == "__main__":
    asyncio.run(run_benchmark())
