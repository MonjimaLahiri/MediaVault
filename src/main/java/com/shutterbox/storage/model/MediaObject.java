package com.shutterbox.storage.model;

import java.time.Instant;

/** Metadata for a single stored media object. */
public class MediaObject {
    public enum Tier { HOT, COLD }

    private final String id;
    private final String userId;
    private final long sizeBytes;
    private volatile Instant lastAccessed;
    private volatile Tier tier;

    public MediaObject(String id, String userId, long sizeBytes) {
        this.id = id;
        this.userId = userId;
        this.sizeBytes = sizeBytes;
        this.lastAccessed = Instant.now();
        this.tier = Tier.HOT;
    }

    public String id() { return id; }
    public String userId() { return userId; }
    public long sizeBytes() { return sizeBytes; }
    public Instant lastAccessed() { return lastAccessed; }
    public Tier tier() { return tier; }

    public void touch() { this.lastAccessed = Instant.now(); }
    public void moveTo(Tier tier) { this.tier = tier; }
}
