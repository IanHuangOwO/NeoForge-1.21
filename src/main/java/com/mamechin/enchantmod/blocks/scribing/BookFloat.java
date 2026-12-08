package com.mamechin.enchantmod.blocks.scribing;

/**
 * Where a waiting book floats (pure; author, 2026-12-08): anywhere in the 3 x 3 x 5 space on top of the scribing table, each book on
 * its own smooth wandering path. A path is two slow waves per axis at unrelated speeds, so it never visibly repeats; the same seed
 * and time give the same spot on the server and every client. Positions are from the middle of the table's top.
 */
public final class BookFloat {
    private BookFloat() {}

    /** Half the box's width and its height, and how far a book's middle keeps from the walls. */
    public static final double HALF_WIDTH = 1.5, HEIGHT = 5.0, MARGIN = 0.3;

    /** The spot of the book with this seed at this time (ticks), as {x, y, z}. */
    public static double[] at(long seed, double time) {
        double[] r = new double[12];
        long s = seed * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L;
        for (int i = 0; i < r.length; i++) {
            s ^= s >>> 33;
            s *= 0xFF51AFD7ED558CCDL;
            s ^= s >>> 29;
            r[i] = (s >>> 11) * 0x1.0p-53; // 0 to 1
        }
        double reachXZ = HALF_WIDTH - MARGIN, reachY = (HEIGHT - 2 * MARGIN) / 2;
        double x = reachXZ * wave(r[0], r[1], r[2], r[3], time);
        double z = reachXZ * wave(r[4], r[5], r[6], r[7], time);
        double y = MARGIN + reachY + reachY * wave(r[8], r[9], r[10], r[11], time);
        return new double[] {x, y, z};
    }

    /** Two waves, 0.6 and 0.4 of the reach, so the sum stays within -1 to 1. */
    private static double wave(double speedA, double phaseA, double speedB, double phaseB, double time) {
        double a = 0.008 + 0.010 * speedA, b = 0.013 + 0.012 * speedB; // radians per tick: one sweep takes 10 to 40 s
        return 0.6 * Math.sin(a * time + phaseA * 2 * Math.PI) + 0.4 * Math.sin(b * time + phaseB * 2 * Math.PI);
    }

    /** A book's seed: the table's position and the book's slot. */
    public static long seed(long blockPos, int slot) {
        return blockPos * 31 + slot;
    }
}
