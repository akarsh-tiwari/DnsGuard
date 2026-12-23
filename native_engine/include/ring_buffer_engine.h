#ifndef DNSGUARD_RING_BUFFER_ENGINE_H
#define DNSGUARD_RING_BUFFER_ENGINE_H

#include <array>
#include <atomic>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

namespace dnsguard {

enum class ThreatClass : uint8_t {
    Safe = 0,
    Ad = 1,
    Tracker = 2,
    MalwarePhishing = 3
};

struct DomainScoreResult {
    ThreatClass label;
    float confidence;
    std::array<float, 4> probabilities;
    bool should_block;
    double inference_us;
};

struct DnsTelemetryEvent {
    uint64_t timestamp_ms;
    std::string domain;
    std::string resolver_id;
    float latency_ms;
    ThreatClass threat_class;
    bool blocked;
    bool cache_hit;
};

/**
 * Lock-friendly bounded ring buffer for live DNS query telemetry.
 */
class TelemetryRingBuffer {
public:
    static constexpr size_t CAPACITY = 512;

    TelemetryRingBuffer();
    void push(const DnsTelemetryEvent &event);
    std::vector<DnsTelemetryEvent> snapshot(size_t max_items) const;
    uint64_t total_queries() const;
    uint64_t total_blocked() const;
    void clear();

private:
    mutable std::mutex mu_;
    std::array<DnsTelemetryEvent, CAPACITY> slots_;
    size_t write_idx_{0};
    size_t count_{0};
    std::atomic<uint64_t> total_queries_{0};
    std::atomic<uint64_t> total_blocked_{0};
};

/**
 * Fast-path (<5ms) on-device C++ domain classifier consuming exported
 * heuristic_weights.json (with optional LiteRT C API runtime hook).
 */
class FastDomainScorer {
public:
    static constexpr size_t NUM_FEATURES = 16;
    static constexpr size_t NUM_CLASSES = 4;

    FastDomainScorer();
    std::array<float, NUM_FEATURES> extract_features(const std::string &domain) const;
    DomainScoreResult score(const std::string &domain) const;
    void update_weights(
        const std::array<std::array<float, NUM_FEATURES>, NUM_CLASSES> &weights,
        const std::array<float, NUM_CLASSES> &biases
    );

private:
    std::array<std::array<float, NUM_FEATURES>, NUM_CLASSES> weights_;
    std::array<float, NUM_CLASSES> biases_;
    mutable std::mutex weight_mu_;
};

} // namespace dnsguard

#endif // DNSGUARD_RING_BUFFER_ENGINE_H
