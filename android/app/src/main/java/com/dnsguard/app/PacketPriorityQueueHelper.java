package com.dnsguard.app;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * On-device app priority/throttle queue scheduler metadata for background vs foreground priority apps.
 * Note: Enforces local DNS resolution priority & socket pacing; cannot override cellular tower QCI/5QI.
 */
public final class PacketPriorityQueueHelper {

    public enum PriorityClass {
        FOREGROUND_PRIORITY(10, 0),
        STANDARD(5, 15),
        BACKGROUND_THROTTLED(1, 180);

        public final int weight;
        public final long pacingDelayMs;

        PriorityClass(int weight, long pacingDelayMs) {
            this.weight = weight;
            this.pacingDelayMs = pacingDelayMs;
        }
    }

    private final ConcurrentHashMap<String, PriorityClass> appPriorities = new ConcurrentHashMap<>();

    public void setPriority(String packageName, PriorityClass priorityClass) {
        if (packageName != null && !packageName.isEmpty() && priorityClass != null) {
            appPriorities.put(packageName, priorityClass);
        }
    }

    public PriorityClass getPriority(String packageName) {
        if (packageName == null) return PriorityClass.STANDARD;
        PriorityClass found = appPriorities.get(packageName);
        return found != null ? found : PriorityClass.STANDARD;
    }

    public long computePacingDelayMs(String packageName, boolean weakSignalMode) {
        PriorityClass cls = getPriority(packageName);
        if (weakSignalMode && cls == PriorityClass.BACKGROUND_THROTTLED) {
            return cls.pacingDelayMs * 2L;
        }
        return cls.pacingDelayMs;
    }

    public Map<String, PriorityClass> snapshot() {
        return Collections.unmodifiableMap(appPriorities);
    }
}
