package uk.co.playerready.pulsenetwork;

/** One backend's health state. Startup is silent until an initial successful probe arms it. */
final class AvailabilityTracker {
    private final long outageMs, recoveryMs, cooldownMs;
    private boolean armed, outage;
    private Long failedAt, recoveringAt, announcedAt;
    AvailabilityTracker(AvailabilityConfig config) {
        outageMs = config.outageSeconds() * 1000L; recoveryMs = config.recoverySeconds() * 1000L;
        cooldownMs = config.cooldownSeconds() * 1000L;
    }
    synchronized boolean sample(boolean healthy, long now) {
        if (!armed) { if (healthy) armed = true; return false; }
        if (!healthy) {
            if (failedAt == null) failedAt = now;
            if (now - failedAt >= outageMs) outage = true;
            recoveringAt = null;
            return false;
        }
        if (failedAt == null) return false;
        if (!outage && now - failedAt < outageMs) { failedAt = null; return false; }
        outage = true;
        if (recoveringAt == null) recoveringAt = now;
        if (now - recoveringAt < recoveryMs) return false;
        failedAt = null; recoveringAt = null; outage = false;
        if (announcedAt != null && now - announcedAt < cooldownMs) return false;
        announcedAt = now;
        return true;
    }
}
