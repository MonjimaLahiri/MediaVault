package com.shutterbox.storage.api;

import com.shutterbox.storage.config.QuotaExceededException;
import com.shutterbox.storage.lifecycle.LifecycleEngine;
import com.shutterbox.storage.model.MediaObject;
import com.shutterbox.storage.model.StorageTier;
import com.shutterbox.storage.model.UsageView;
import com.shutterbox.storage.quota.QuotaService;
import com.shutterbox.storage.service.StorageService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** REST surface for uploads, downloads, usage and tier changes. */
@RestController
@RequestMapping("/v1")
public class StorageController {

    private final StorageService storage;
    private final QuotaService quota;
    private final LifecycleEngine lifecycle;

    public StorageController(StorageService storage, QuotaService quota, LifecycleEngine lifecycle) {
        this.storage = storage;
        this.quota = quota;
        this.lifecycle = lifecycle;
    }

    @PostMapping("/media")
    public ResponseEntity<?> upload(
            @RequestParam String userId,
            @RequestParam long sizeBytes,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        try {
            MediaObject obj = storage.upload(userId, sizeBytes, idempotencyKey);
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", obj.id()));
        } catch (QuotaExceededException e) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/media/{id}")
    public ResponseEntity<?> download(@PathVariable String id) {
        return storage.download(id)
                .<ResponseEntity<?>>map(o -> ResponseEntity.ok(Map.of("id", o.id(), "tier", o.tier())))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/users/{userId}/usage")
    public UsageView usage(@PathVariable String userId) {
        return quota.usage(userId);
    }

    @PutMapping("/users/{userId}/tier")
    public UsageView setTier(@PathVariable String userId, @RequestParam StorageTier tier) {
        quota.setTier(userId, tier);
        return quota.usage(userId);
    }

    @PostMapping("/lifecycle/run")
    public Map<String, Integer> runLifecycle() {
        return Map.of("migrated", lifecycle.sweep());
    }
}
