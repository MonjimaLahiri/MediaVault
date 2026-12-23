package com.shutterbox.storage.lifecycle;

import com.shutterbox.storage.model.MediaObject;
import com.shutterbox.storage.service.EventPublisher;
import com.shutterbox.storage.service.StorageService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Scans stored media and migrates objects that have not been accessed within the cold threshold
 * from HOT to COLD storage, cutting hot-tier cost, and emits an event per transition.
 */
@Component
public class LifecycleEngine {

    private static final Duration COLD_THRESHOLD = Duration.ofDays(30);

    private final StorageService storage;
    private final EventPublisher events;

    public LifecycleEngine(StorageService storage, EventPublisher events) {
        this.storage = storage;
        this.events = events;
    }

    /** Runs on a schedule; also invokable on demand via the API. Returns objects migrated. */
    @Scheduled(fixedDelayString = "PT1H")
    public int sweep() {
        Instant cutoff = Instant.now().minus(COLD_THRESHOLD);
        int migrated = 0;
        for (MediaObject obj : storage.all().values()) {
            if (obj.tier() == MediaObject.Tier.HOT && obj.lastAccessed().isBefore(cutoff)) {
                obj.moveTo(MediaObject.Tier.COLD);
                events.publish("media.tiered", obj.userId(), obj.id() + ":HOT->COLD");
                migrated++;
            }
        }
        return migrated;
    }
}
