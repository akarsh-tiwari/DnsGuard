#!/usr/bin/env python3
"""
DnsGuard v1.0.0 — Domain Feature Extractor (16-feature vector)
Shared feature specification mirrored by native_engine/src/ring_buffer_engine.cpp
and Android on-device fast-path scorer (<5ms inference).
"""

from __future__ import annotations

import math
import re
from collections import Counter
from typing import Dict, List

CLASS_NAMES = ["Safe", "Ad", "Tracker", "Malware/Phishing"]

FEATURE_NAMES = [
    "domain_length_norm",
    "shannon_entropy_norm",
    "digit_ratio",
    "hyphen_ratio",
    "subdomain_depth_norm",
    "tld_risk_score",
    "is_punycode",
    "ad_keyword_hit",
    "tracker_keyword_hit",
    "phishing_keyword_hit",
    "consonant_cluster_ratio",
    "max_label_length_norm",
    "bigram_entropy_norm",
    "hex_like_ratio",
    "numeric_label_flag",
    "brand_lookalike_flag",
]

HIGH_RISK_TLDS = {
    "xyz": 0.72, "top": 0.85, "tk": 0.95, "ml": 0.92, "ga": 0.90, "cf": 0.90,
    "gq": 0.92, "zip": 0.88, "mov": 0.80, "click": 0.84, "buzz": 0.78,
    "work": 0.70, "icu": 0.86, "loan": 0.90, "cfd": 0.82, "sbs": 0.80,
    "info": 0.45, "biz": 0.42, "online": 0.55, "site": 0.58, "live": 0.48,
    "com": 0.12, "org": 0.08, "net": 0.15, "edu": 0.02, "gov": 0.01,
    "in": 0.10, "io": 0.14, "dev": 0.08, "app": 0.09, "co": 0.22,
}

AD_KEYWORDS = (
    "adservice", "doubleclick", "googlesyndication", "adnxs", "adsystem",
    "adsrvr", "taboola", "outbrain", "pubmatic", "rubicon", "criteo",
    "banner", "popads", "adclick", "pagead", "sponsored", "admob", "unityads",
)

TRACKER_KEYWORDS = (
    "analytics", "telemetry", "metrics", "pixel", "beacon", "track",
    "segment", "mixpanel", "amplitude", "branch", "appsflyer", "adjust",
    "braze", "clarity", "hotjar", "sentry", "crashlytics", "scorecard",
    "demdex", "omtrdc", "fingerprint", "collect", "events", "stats",
)

PHISHING_KEYWORDS = (
    "login-verify", "secure-update", "account-verify", "kyc-update",
    "upi-refund", "bank-alert", "wallet-sync", "signin-check",
    "passwd", "credential", "suspended", "urgent-action", "free-crypto",
    "airdrop-claim", "bonus-claim", "verify-id", "support-desk",
)

PROTECTED_BRANDS = (
    "google", "paypal", "amazon", "apple", "microsoft", "sbi", "hdfc",
    "icici", "paytm", "phonepe", "npci", "whatsapp", "netflix", "github",
)


def shannon_entropy(text: str) -> float:
    if not text:
        return 0.0
    counts = Counter(text)
    length = len(text)
    return -sum((c / length) * math.log2(c / length) for c in counts.values())


def bigram_entropy(text: str) -> float:
    if len(text) < 2:
        return 0.0
    bigrams = [text[i : i + 2] for i in range(len(text) - 1)]
    counts = Counter(bigrams)
    total = len(bigrams)
    return -sum((c / total) * math.log2(c / total) for c in counts.values())


def extract_features(raw_domain: str) -> List[float]:
    domain = raw_domain.strip().lower().rstrip(".")
    if not domain:
        return [0.0] * len(FEATURE_NAMES)

    labels = [lbl for lbl in domain.split(".") if lbl]
    tld = labels[-1] if labels else ""
    body = ".".join(labels[:-1]) if len(labels) > 1 else domain
    flat_body = body.replace(".", "")

    length = len(domain)
    length_norm = min(length / 64.0, 1.0)

    ent = shannon_entropy(flat_body)
    ent_norm = min(ent / 5.0, 1.0)

    digits = sum(ch.isdigit() for ch in flat_body)
    digit_ratio = digits / max(len(flat_body), 1)

    hyphens = flat_body.count("-")
    hyphen_ratio = min((hyphens / max(len(flat_body), 1)) * 4.0, 1.0)

    subdomain_depth = max(len(labels) - 2, 0)
    subdomain_depth_norm = min(subdomain_depth / 5.0, 1.0)

    tld_risk = HIGH_RISK_TLDS.get(tld, 0.35)
    is_punycode = 1.0 if any(lbl.startswith("xn--") for lbl in labels) else 0.0

    ad_hit = 1.0 if any(k in domain for k in AD_KEYWORDS) else 0.0
    tracker_hit = 1.0 if any(k in domain for k in TRACKER_KEYWORDS) else 0.0
    phish_hit = 1.0 if any(k in domain for k in PHISHING_KEYWORDS) else 0.0

    consonant_clusters = re.findall(r"[bcdfghjklmnpqrstvwxyz]{4,}", flat_body)
    consonant_cluster_ratio = min(
        sum(len(c) for c in consonant_clusters) / max(len(flat_body), 1), 1.0
    )

    max_label_len = max((len(lbl) for lbl in labels), default=0)
    max_label_norm = min(max_label_len / 32.0, 1.0)

    bg_ent_norm = min(bigram_entropy(flat_body) / 6.0, 1.0)

    hex_chars = sum(ch in "0123456789abcdef" for ch in flat_body)
    hex_like_ratio = (
        hex_chars / max(len(flat_body), 1) if len(flat_body) >= 8 else 0.0
    )

    numeric_label_flag = 1.0 if any(lbl.isdigit() for lbl in labels[:-1]) else 0.0

    registered = labels[-2] if len(labels) >= 2 else domain
    brand_lookalike = 0.0
    for brand in PROTECTED_BRANDS:
        if brand in domain and registered != brand:
            brand_lookalike = 1.0
            break

    return [
        round(length_norm, 6),
        round(ent_norm, 6),
        round(digit_ratio, 6),
        round(hyphen_ratio, 6),
        round(subdomain_depth_norm, 6),
        round(tld_risk, 6),
        is_punycode,
        ad_hit,
        tracker_hit,
        phish_hit,
        round(consonant_cluster_ratio, 6),
        round(max_label_norm, 6),
        round(bg_ent_norm, 6),
        round(hex_like_ratio, 6),
        numeric_label_flag,
        brand_lookalike,
    ]


def explain_features(domain: str) -> Dict[str, float]:
    vec = extract_features(domain)
    return dict(zip(FEATURE_NAMES, vec))


if __name__ == "__main__":
    samples = [
        "api.github.com",
        "pagead2.googlesyndication.com",
        "events.telemetry.mixpanel.com",
        "hdfc-kyc-update-verify.tk",
        "xn--pple-43d.login-verify.xyz",
    ]
    for s in samples:
        print(s, "->", explain_features(s))
