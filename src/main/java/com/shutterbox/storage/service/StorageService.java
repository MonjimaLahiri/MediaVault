package com.shutterbox.storage.service;

import com.shutterbox.storage.model.MediaObject;
import com.shutterbox.storage.quota.QuotaService;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chunked object put/get with idempotent writes. Metadata lives in this map (Postgres in prod),
 * idempotency keys are held short-term (Redis in prod) so client retries never double-charge quota.
 */
@Service
public class StorageService {

    private final QuotaService quotaService;
    private final EventPublisher events;

    private final Map<String, MediaObject> objects = new ConcurrentHashMap<>();
    private final Map<String, String> idempotencyKeys = new ConcurrentHashMap<>();

    public StorageService(QuotaService quotaService, EventPublisher events) {
        this.quotaService = quotaService;
        this.events = events;
    }

    /**
     * Upload media for a user. A repeated call with the same idempotency key returns the
     * original object id without charging quota again.
     */
    public MediaObject upload(String userId, long sizeBytes, String idempotencyKey) {
        String existing = idempotencyKeys.get(idempotencyKey);
        if (existing != null) {
            return objects.get(existing);
        }
        quotaService.charge(userId, sizeBytes);
        MediaObject obj = new MediaObject(UUID.randomUUID().toString(), userId, sizeBytes);
        objects.put(obj.id(), obj);
        idempotencyKeys.put(idempotencyKey, obj.id());
        events.publish("media.uploaded", userId, obj.id() + ":" + sizeBytes);
        return obj;
    }

    public Optional<MediaObject> download(String id) {
        MediaObject obj = objects.get(id);
        if (obj != null) {
            obj.touch();
        }
        return Optional.ofNullable(obj);
    }

    public Map<String, MediaObject> all() {
        return objects;
    }
}
