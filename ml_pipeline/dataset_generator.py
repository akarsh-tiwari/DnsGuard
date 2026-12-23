#!/usr/bin/env python3
"""
DnsGuard v1.0.0 — Synthetic + Curated Domain Dataset Generator
Produces a balanced multi-class CSV dataset for LiteRT domain classification:
0 = Safe, 1 = Ad, 2 = Tracker, 3 = Malware/Phishing.
"""

from __future__ import annotations

import argparse
import csv
import random
import string
from pathlib import Path
from typing import List, Tuple

from feature_extractor import CLASS_NAMES, FEATURE_NAMES, extract_features

SAFE_SEEDS = [
    "github.com", "api.github.com", "stackoverflow.com", "developer.android.com",
    "docs.flutter.dev", "crates.io", "wikipedia.org", "cloudflare.com",
    "quad9.net", "npci.org.in", "upi.sbi.co.in", "netbanking.hdfcbank.com",
    "icicibank.com", "play.google.com", "mail.google.com", "cdn.jsdelivr.net",
    "mozilla.org", "kernel.org", "python.org", "openai.com", "signal.org",
    "proton.me", "aws.amazon.com", "cloud.google.com", "news.ycombinator.com",
]

AD_SEEDS = [
    "pagead2.googlesyndication.com", "googleads.g.doubleclick.net",
    "adservice.google.com", "ads.pubmatic.com", "ib.adnxs.com",
    "rtb.criteo.com", "cdn.taboola.com", "widgets.outbrain.com",
    "ad.doubleclick.net", "ads.unityads.unity3d.com", "admob.google.com",
    "popads.net", "banner.adsrvr.org", "sponsored.rubiconproject.com",
]

TRACKER_SEEDS = [
    "www.google-analytics.com", "telemetry.mozilla.org", "api.mixpanel.com",
    "api.segment.io", "events.appsflyer.com", "app.adjust.com",
    "metrics.icloud.com", "clarity.ms", "static.hotjar.com",
    "in.appcenter.ms", "firebaselogging.googleapis.com", "beacon.scorecardresearch.com",
    "pixel.facebook.com", "track.braze.com", "collect.amplitude.com",
]

MALWARE_SEEDS = [
    "hdfc-kyc-update-verify.tk", "sbi-bank-alert-login.xyz",
    "upi-refund-claim-now.top", "xn--pple-43d.login-verify.xyz",
    "paytm-wallet-sync-urgent.icu", "free-crypto-airdrop-claim.click",
    "microsoft-account-verify-8821.ml", "google-passwd-reset-991.gq",
]


def random_dga(rng: random.Random) -> str:
    length = rng.randint(14, 28)
    alphabet = string.ascii_lowercase + string.digits
    label = "".join(rng.choices(alphabet, k=length))
    tld = rng.choice(["xyz", "top", "tk", "icu", "cfd", "gq", "ml", "click"])
    sub = "".join(rng.choices("0123456789abcdef", k=rng.randint(6, 12)))
    return f"{sub}.{label}.{tld}"


def random_phish(rng: random.Random) -> str:
    brand = rng.choice(["hdfc", "sbi", "icici", "paytm", "phonepe", "paypal", "google", "apple", "amazon"])
    lure = rng.choice(["login-verify", "kyc-update", "upi-refund", "secure-update", "account-verify", "bank-alert"])
    tld = rng.choice(["xyz", "top", "tk", "click", "icu", "online", "site"])
    num = rng.randint(10, 9999)
    prefix = "xn--" if rng.random() < 0.25 else ""
    return f"{prefix}{brand}-{lure}-{num}.{tld}"


def random_ad(rng: random.Random) -> str:
    sub = rng.choice(["ads", "adservice", "pagead", "banner", "rtb", "adclick", "pubmatic", "criteo", "doubleclick"])
    mid = rng.choice(["media", "serve", "cdn", "edge", "bid", "syndication", "network"])
    num = rng.randint(1, 99)
    tld = rng.choice(["com", "net", "io", "click", "online"])
    return f"{sub}{num}.{mid}.{tld}"


def random_tracker(rng: random.Random) -> str:
    sub = rng.choice(["analytics", "telemetry", "metrics", "events", "pixel", "beacon", "collect", "stats", "track"])
    mid = rng.choice(["mobile", "sdk", "app", "cloud", "data", "insights", "segment", "mixpanel"])
    tld = rng.choice(["com", "io", "net", "co"])
    return f"{sub}.{mid}{rng.randint(1, 40)}.{tld}"


def random_safe(rng: random.Random) -> str:
    sub = rng.choice(["www", "api", "cdn", "docs", "m", "static", "auth", "status", ""])
    name = rng.choice([
        "cloud", "portal", "banking", "shop", "mail", "video", "music",
        "weather", "maps", "travel", "health", "books", "forum", "code",
    ])
    tld = rng.choice(["com", "org", "dev", "io", "in", "net", "edu", "app"])
    return f"{sub}.{name}.{tld}" if sub else f"{name}.{tld}"


def generate_dataset(samples_per_class: int = 1200, seed: int = 42) -> List[Tuple[str, int]]:
    rng = random.Random(seed)
    rows: List[Tuple[str, int]] = []

    for d in SAFE_SEEDS:
        rows.append((d, 0))
    for d in AD_SEEDS:
        rows.append((d, 1))
    for d in TRACKER_SEEDS:
        rows.append((d, 2))
    for d in MALWARE_SEEDS:
        rows.append((d, 3))

    for _ in range(samples_per_class):
        rows.append((random_safe(rng), 0))
        rows.append((random_ad(rng), 1))
        rows.append((random_tracker(rng), 2))
        rows.append((random_dga(rng) if rng.random() < 0.45 else random_phish(rng), 3))

    rng.shuffle(rows)
    return rows


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate DnsGuard domain dataset")
    parser.add_argument("--out", type=Path, default=Path("datasets/dnsguard_domains.csv"))
    parser.add_argument("--per-class", type=int, default=1200)
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    args.out.parent.mkdir(parents=True, exist_ok=True)
    rows = generate_dataset(samples_per_class=args.per_class, seed=args.seed)

    with args.out.open("w", newline="", encoding="utf-8") as fh:
        writer = csv.writer(fh)
        writer.writerow(["domain", "label", "class_name", *FEATURE_NAMES])
        for domain, label in rows:
            feats = extract_features(domain)
            writer.writerow([domain, label, CLASS_NAMES[label], *feats])

    print(f"Wrote {len(rows)} labeled domain rows to {args.out}")


if __name__ == "__main__":
    main()
