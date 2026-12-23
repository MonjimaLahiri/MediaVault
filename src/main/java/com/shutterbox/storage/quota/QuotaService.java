package com.shutterbox.storage.quota;

import com.shutterbox.storage.config.QuotaExceededException;
import com.shutterbox.storage.model.StorageTier;
import com.shutterbox.storage.model.UsageView;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Accounts bytes used per user against their {@link StorageTier} and enforces limits.
 * Backed by an in-memory map here; in production this is Postgres with a Redis read cache.
 */
@Service
public class QuotaService {

    private final Map<String, AtomicLong> usedBytes = new ConcurrentHashMap<>();
    private final Map<String, StorageTier> tiers = new ConcurrentHashMap<>();

    /** Reserve {@code bytes} for a user, failing atomically if it would exceed the limit. */
    public void charge(String userId, long bytes) {
        StorageTier tier = tierOf(userId);
        AtomicLong counter = usedBytes.computeIfAbsent(userId, k -> new AtomicLong());
        long updated = counter.addAndGet(bytes);
        if (updated > tier.limitBytes()) {
            counter.addAndGet(-bytes); // roll back the reservation
            throw new QuotaExceededException(
                    "User " + userId + " exceeded " + tier + " limit");
        }
    }

    public void release(String userId, long bytes) {
        AtomicLong counter = usedBytes.get(userId);
        if (counter != null) {
            counter.updateAndGet(v -> Math.max(0, v - bytes));
        }
    }

    public UsageView usage(String userId) {
        long used = usedBytes.getOrDefault(userId, new AtomicLong()).get();
        return UsageView.of(userId, tierOf(userId), used);
    }

    public void setTier(String userId, StorageTier tier) {
        tiers.put(userId, tier);
    }

    private StorageTier tierOf(String userId) {
        return tiers.getOrDefault(userId, StorageTier.FREE);
    }
}
