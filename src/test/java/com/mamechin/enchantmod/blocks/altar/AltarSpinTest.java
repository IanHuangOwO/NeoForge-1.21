package com.mamechin.enchantmod.blocks.altar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AltarSpinTest {
    @Test
    void higherLevelsTakeLongerAndHigherTiersFaster() {
        assertEquals(60, AltarSpin.chargeTicks(1, 60, 1200), "one book: 3 s");
        assertEquals(180, AltarSpin.chargeTicks(3, 60, 1200), "three books: 9 s");
        assertEquals(1, AltarSpin.chargeTicks(0, 60, 1200), "never zero ticks");
        assertEquals(1200, AltarSpin.chargeTicks(546, 100, 1200), "many books: capped at 60 s");
    }

    @Test
    void speedRisesHoldsAndFalls() {
        assertEquals(0.5F, AltarSpin.speed(AltarSpin.WARMUP, 30, 60));
        assertEquals(1, AltarSpin.speed(AltarSpin.WARMUP, 90, 60));
        assertEquals(1, AltarSpin.speed(AltarSpin.CHARGE, 5, 100));
        assertEquals(1, AltarSpin.speed(AltarSpin.FINALE, 5, 100), "full speed through the finale");
        assertEquals(0.25F, AltarSpin.speed(AltarSpin.COOLDOWN, 30, 40));
        assertEquals(0, AltarSpin.speed(AltarSpin.IDLE, 10, 10));
    }
}
