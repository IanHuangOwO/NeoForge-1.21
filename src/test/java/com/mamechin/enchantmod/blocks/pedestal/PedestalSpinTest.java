package com.mamechin.enchantmod.blocks.pedestal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PedestalSpinTest {
    @Test
    void higherLevelsTakeLongerAndHigherTiersFaster() {
        assertEquals(60, PedestalSpin.chargeTicks(1, 60, 1200), "one book: 3 s");
        assertEquals(180, PedestalSpin.chargeTicks(3, 60, 1200), "three books: 9 s");
        assertEquals(1, PedestalSpin.chargeTicks(0, 60, 1200), "never zero ticks");
        assertEquals(1200, PedestalSpin.chargeTicks(546, 100, 1200), "many books: capped at 60 s");
    }

    @Test
    void speedRisesHoldsAndFalls() {
        assertEquals(0.5F, PedestalSpin.speed(PedestalSpin.WARMUP, 30, 60));
        assertEquals(1, PedestalSpin.speed(PedestalSpin.WARMUP, 90, 60));
        assertEquals(1, PedestalSpin.speed(PedestalSpin.CHARGE, 5, 100));
        assertEquals(1, PedestalSpin.speed(PedestalSpin.FINALE, 5, 100), "full speed through the finale");
        assertEquals(0.25F, PedestalSpin.speed(PedestalSpin.COOLDOWN, 30, 40));
        assertEquals(0, PedestalSpin.speed(PedestalSpin.IDLE, 10, 10));
    }
}
