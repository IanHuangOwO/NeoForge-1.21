package com.mamechin.enchantmod.blocks.pedestal;

/**
 * Phases and timing of an enchanting at the pedestal (pure; author, 2026-11-23: one enchant at a time, each as long as its power takes to
 * flow). {@link #WARMUP}: the pedestal spins up, {@code ramp_up_ticks}. {@link #CHARGE}: one enchant at a time, its rolled
 * level times the cost per level of power, drawn from the books it needs, each book taking {@code drain_ticks_per_book}
 * (author, 2026-11-24: 5 s a book), {@code max_charge_ticks} in all at most (author, 2026-12-04: 60 s); its power flows into the altar,
 * then the next one charges. {@link #FINALE} (author, 2026-12-06): the last ribbon is pulled into the altar ({@code PedestalBlockEntity.TRAIL_TICKS}),
 * then the cube shatters into threads that orbit the item as a vortex and merge into it, {@code finale_ticks}; the enchants are fixed
 * onto the item at its end. {@link #COOLDOWN}: the spin slows down, {@code ramp_down_ticks}.
 */
public final class PedestalSpin {
    public static final int IDLE = 0, WARMUP = 1, CHARGE = 2, COOLDOWN = 3, FINALE = 4;
    /** Waiting for its altar while another pedestal enchants with it (author, 2026-12-06); does not spin. */
    public static final int QUEUED = 5;

    private PedestalSpin() {}

    /** Ticks to drain {@code books} books at {@code ticksPerBook} each, at least one and at most {@code max}. */
    public static int chargeTicks(int books, int ticksPerBook, int max) {
        return (int) Math.max(1, Math.min(max, (long) books * ticksPerBook));
    }

    /** Spin speed from 0 to 1 at {@code ticks} into a phase lasting {@code length}: rising in the warm-up, full while charging, falling after. */
    public static float speed(int phase, float ticks, int length) {
        float f = length <= 0 ? 1 : Math.max(0, Math.min(1, ticks / length));
        return switch (phase) {
            case WARMUP -> f;
            case CHARGE, FINALE -> 1;
            case COOLDOWN -> 1 - f;
            default -> 0;
        };
    }
}
