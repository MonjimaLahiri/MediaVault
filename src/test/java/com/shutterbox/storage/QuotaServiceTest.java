package com.shutterbox.storage;

import com.shutterbox.storage.config.QuotaExceededException;
import com.shutterbox.storage.model.StorageTier;
import com.shutterbox.storage.model.UsageView;
import com.shutterbox.storage.quota.QuotaService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuotaServiceTest {

    @Test
    void chargeAndReport() {
        QuotaService q = new QuotaService();
        q.charge("u1", 5L * 1024 * 1024 * 1024); // 5 GB on FREE (15 GB)
        UsageView v = q.usage("u1");
        assertEquals(StorageTier.FREE, v.tier());
        assertTrue(v.headroomBytes() > 0);
        assertEquals(5L * 1024 * 1024 * 1024, v.usedBytes());
    }

    @Test
    void rejectsOverLimitAndRollsBack() {
        QuotaService q = new QuotaService();
        assertThrows(QuotaExceededException.class,
                () -> q.charge("u2", 20L * 1024 * 1024 * 1024)); // > 15 GB FREE
        assertEquals(0, q.usage("u2").usedBytes(), "failed charge must not leak usage");
    }

    @Test
    void upgradeGrantsHeadroom() {
        QuotaService q = new QuotaService();
        q.setTier("u3", StorageTier.PLUS);
        q.charge("u3", 20L * 1024 * 1024 * 1024); // fits in 100 GB PLUS
        assertEquals(StorageTier.PLUS, q.usage("u3").tier());
    }
}
