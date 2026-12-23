#include "ring_buffer_engine.h"

#include <algorithm>
#include <cctype>
#include <chrono>
#include <cmath>
#include <unordered_map>

namespace dnsguard {

TelemetryRingBuffer::TelemetryRingBuffer() = default;

void TelemetryRingBuffer::push(const DnsTelemetryEvent &event) {
    {
        std::lock_guard<std::mutex> lock(mu_);
        slots_[write_idx_] = event;
        write_idx_ = (write_idx_ + 1) % CAPACITY;
        if (count_ < CAPACITY) {
            count_++;
        }
    }
    total_queries_.fetch_add(1, std::memory_order_relaxed);
    if (event.blocked) {
        total_blocked_.fetch_add(1, std::memory_order_relaxed);
    }
}

std::vector<DnsTelemetryEvent> TelemetryRingBuffer::snapshot(size_t max_items) const {
    std::lock_guard<std::mutex> lock(mu_);
    size_t n = std::min(count_, max_items);
    std::vector<DnsTelemetryEvent> out;
    out.reserve(n);
    for (size_t i = 0; i < n; ++i) {
        size_t idx = (write_idx_ + CAPACITY - 1 - i) % CAPACITY;
        out.push_back(slots_[idx]);
    }
    return out;
}

uint64_t TelemetryRingBuffer::total_queries() const {
    return total_queries_.load(std::memory_order_relaxed);
}

uint64_t TelemetryRingBuffer::total_blocked() const {
    return total_blocked_.load(std::memory_order_relaxed);
}

void TelemetryRingBuffer::clear() {
    std::lock_guard<std::mutex> lock(mu_);
    write_idx_ = 0;
    count_ = 0;
    total_queries_.store(0, std::memory_order_relaxed);
    total_blocked_.store(0, std::memory_order_relaxed);
}

// Mirror of ml_pipeline/assets/heuristic_weights.json
FastDomainScorer::FastDomainScorer()
    : weights_{{
          {{-1.45f, -1.60f, -1.85f, -1.70f, -0.85f, -2.65f, -3.20f, -4.60f,
            -4.40f, -5.10f, -1.55f, -1.20f, -1.35f, -1.40f, -1.10f, -3.90f}},
          {{ 0.45f,  0.10f,  0.25f,  0.20f,  0.65f,  0.30f, -0.40f,  5.85f,
            -1.20f, -1.50f, -0.35f,  0.20f,  0.15f, -0.25f,  0.40f, -0.80f}},
          {{ 0.40f,  0.15f,  0.15f,  0.10f,  0.55f,  0.15f, -0.45f, -1.25f,
             5.70f, -1.40f, -0.30f,  0.25f,  0.20f,  0.10f,  0.25f, -0.75f}},
          {{ 1.35f,  2.15f,  2.20f,  2.10f,  0.40f,  3.10f,  4.25f, -1.40f,
            -1.35f,  6.20f,  2.30f,  1.45f,  1.60f,  1.95f,  0.95f,  4.85f}},
      }},
      biases_{{3.80f, -1.65f, -1.60f, -4.10f}} {}

void FastDomainScorer::update_weights(
    const std::array<std::array<float, NUM_FEATURES>, NUM_CLASSES> &weights,
    const std::array<float, NUM_CLASSES> &biases
) {
    std::lock_guard<std::mutex> lock(weight_mu_);
    weights_ = weights;
    biases_ = biases;
}

static bool contains_any(const std::string &haystack, const std::vector<const char *> &needles) {
    for (const char *n : needles) {
        if (haystack.find(n) != std::string::npos) return true;
    }
    return false;
}

static float shannon_entropy(const std::string &s) {
    if (s.empty()) return 0.0f;
    int counts[256] = {0};
    for (unsigned char c : s) counts[c]++;
    float ent = 0.0f;
    float len = static_cast<float>(s.size());
    for (int c : counts) {
        if (c > 0) {
            float p = static_cast<float>(c) / len;
            ent -= p * std::log2(p);
        }
    }
    return ent;
}

std::array<float, FastDomainScorer::NUM_FEATURES> FastDomainScorer::extract_features(
    const std::string &raw
) const {
    std::string domain;
    domain.reserve(raw.size());
    for (char c : raw) {
        if (!std::isspace(static_cast<unsigned char>(c))) {
            domain.push_back(static_cast<char>(std::tolower(static_cast<unsigned char>(c))));
        }
    }
    while (!domain.empty() && domain.back() == '.') domain.pop_back();

    std::array<float, NUM_FEATURES> f{};
    if (domain.empty()) return f;

    std::vector<std::string> labels;
    size_t start = 0;
    while (start < domain.size()) {
        size_t dot = domain.find('.', start);
        if (dot == std::string::npos) dot = domain.size();
        if (dot > start) labels.push_back(domain.substr(start, dot - start));
        start = dot + 1;
    }
    const std::string tld = labels.empty() ? "" : labels.back();
    std::string flat_body;
    for (size_t i = 0; i + 1 < labels.size(); ++i) flat_body += labels[i];
    if (flat_body.empty()) flat_body = domain;

    f[0] = std::min(static_cast<float>(domain.size()) / 64.0f, 1.0f);
    f[1] = std::min(shannon_entropy(flat_body) / 5.0f, 1.0f);

    size_t digits = 0, hyphens = 0, hex_chars = 0, max_lbl = 0;
    size_t consonant_run = 0, consonant_cluster_chars = 0;
    bool punycode = false, numeric_lbl = false;

    for (size_t i = 0; i < labels.size(); ++i) {
        const auto &lbl = labels[i];
        max_lbl = std::max(max_lbl, lbl.size());
        if (lbl.rfind("xn--", 0) == 0) punycode = true;
        if (i + 1 < labels.size() && !lbl.empty() &&
            std::all_of(lbl.begin(), lbl.end(), [](unsigned char ch) { return std::isdigit(ch); })) {
            numeric_lbl = true;
        }
    }

    for (char ch : flat_body) {
        if (std::isdigit(static_cast<unsigned char>(ch))) digits++;
        if (ch == '-') hyphens++;
        if ((ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f')) hex_chars++;
        bool is_cons = (ch >= 'b' && ch <= 'z' && ch != 'e' && ch != 'i' && ch != 'o' && ch != 'u');
        if (is_cons) {
            consonant_run++;
        } else {
            if (consonant_run >= 4) consonant_cluster_chars += consonant_run;
            consonant_run = 0;
        }
    }
    if (consonant_run >= 4) consonant_cluster_chars += consonant_run;

    const float denom = std::max(1.0f, static_cast<float>(flat_body.size()));
    f[2] = static_cast<float>(digits) / denom;
    f[3] = std::min((static_cast<float>(hyphens) / denom) * 4.0f, 1.0f);
    f[4] = std::min(static_cast<float>(labels.size() > 2 ? labels.size() - 2 : 0) / 5.0f, 1.0f);

    static const std::unordered_map<std::string, float> kTldRisk = {
        {"tk", 0.95f}, {"ml", 0.92f}, {"gq", 0.92f}, {"ga", 0.90f}, {"cf", 0.90f},
        {"top", 0.85f}, {"icu", 0.86f}, {"click", 0.84f}, {"xyz", 0.72f},
        {"com", 0.12f}, {"org", 0.08f}, {"net", 0.15f}, {"in", 0.10f}, {"dev", 0.08f}
    };
    auto it = kTldRisk.find(tld);
    f[5] = (it != kTldRisk.end()) ? it->second : 0.35f;
    f[6] = punycode ? 1.0f : 0.0f;

    static const std::vector<const char *> kAds = {
        "adservice", "doubleclick", "googlesyndication", "adnxs", "taboola",
        "outbrain", "pubmatic", "criteo", "popads", "pagead", "admob"
    };
    static const std::vector<const char *> kTrackers = {
        "analytics", "telemetry", "metrics", "pixel", "beacon", "mixpanel",
        "segment", "appsflyer", "adjust", "clarity", "hotjar", "scorecard"
    };
    static const std::vector<const char *> kPhish = {
        "login-verify", "kyc-update", "upi-refund", "bank-alert", "account-verify",
        "wallet-sync", "passwd", "airdrop-claim"
    };

    f[7] = contains_any(domain, kAds) ? 1.0f : 0.0f;
    f[8] = contains_any(domain, kTrackers) ? 1.0f : 0.0f;
    f[9] = contains_any(domain, kPhish) ? 1.0f : 0.0f;
    f[10] = std::min(static_cast<float>(consonant_cluster_chars) / denom, 1.0f);
    f[11] = std::min(static_cast<float>(max_lbl) / 32.0f, 1.0f);
    f[12] = std::min(shannon_entropy(domain) / 6.0f, 1.0f);
    f[13] = flat_body.size() >= 8 ? static_cast<float>(hex_chars) / denom : 0.0f;
    f[14] = numeric_lbl ? 1.0f : 0.0f;

    static const std::vector<const char *> kBrands = {
        "google", "paypal", "amazon", "apple", "hdfc", "sbi", "icici", "paytm", "phonepe"
    };
    const std::string reg = labels.size() >= 2 ? labels[labels.size() - 2] : domain;
    float lookalike = 0.0f;
    for (const char *b : kBrands) {
        if (domain.find(b) != std::string::npos && reg != b) {
            lookalike = 1.0f;
            break;
        }
    }
    f[15] = lookalike;
    return f;
}

DomainScoreResult FastDomainScorer::score(const std::string &domain) const {
    auto t0 = std::chrono::steady_clock::now();
    auto feats = extract_features(domain);

    std::array<float, NUM_CLASSES> logits{};
    {
        std::lock_guard<std::mutex> lock(weight_mu_);
        for (size_t c = 0; c < NUM_CLASSES; ++c) {
            float sum = biases_[c];
            for (size_t j = 0; j < NUM_FEATURES; ++j) {
                sum += weights_[c][j] * feats[j];
            }
            logits[c] = sum;
        }
    }

    float max_l = *std::max_element(logits.begin(), logits.end());
    std::array<float, NUM_CLASSES> probs{};
    float exp_sum = 0.0f;
    for (size_t c = 0; c < NUM_CLASSES; ++c) {
        probs[c] = std::exp(logits[c] - max_l);
        exp_sum += probs[c];
    }
    size_t best_c = 0;
    for (size_t c = 0; c < NUM_CLASSES; ++c) {
        probs[c] /= exp_sum;
        if (probs[c] > probs[best_c]) best_c = c;
    }

    auto t1 = std::chrono::steady_clock::now();
    double us = std::chrono::duration<double, std::micro>(t1 - t0).count();

    bool block = (best_c == 3 && probs[3] >= 0.52f) ||
                 (best_c == 1 && probs[1] >= 0.58f) ||
                 (best_c == 2 && probs[2] >= 0.62f);

    return DomainScoreResult{
        static_cast<ThreatClass>(best_c),
        probs[best_c],
        probs,
        block,
        us,
    };
}

} // namespace dnsguard
