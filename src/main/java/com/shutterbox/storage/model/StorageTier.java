package com.shutterbox.storage.model;

/**
 * Storage plans a user can be on. Mirrors a free-vs-paid quota model.
 */
public enum StorageTier {
    FREE(15L * 1024 * 1024 * 1024),          // 15 GB
    PLUS(100L * 1024 * 1024 * 1024),         // 100 GB
    PREMIUM(2L * 1024 * 1024 * 1024 * 1024); // 2 TB

    private final long limitBytes;

    StorageTier(long limitBytes) {
        this.limitBytes = limitBytes;
    }

    public long limitBytes() {
        return limitBytes;
    }
}
