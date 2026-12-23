package com.shutterbox.storage.model;

/** Snapshot of a user's storage journey returned to clients. */
public record UsageView(
        String userId,
        StorageTier tier,
        long usedBytes,
        long limitBytes,
        long headroomBytes,
        double percentUsed) {

    public static UsageView of(String userId, StorageTier tier, long usedBytes) {
        long limit = tier.limitBytes();
        long headroom = Math.max(0, limit - usedBytes);
        double pct = limit == 0 ? 0.0 : Math.round((usedBytes * 10000.0) / limit) / 100.0;
        return new UsageView(userId, tier, usedBytes, limit, headroom, pct);
    }
}
