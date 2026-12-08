package com.mamechin.enchantmod.blocks.scribing;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BookFloatTest {
    @Test
    void staysInsideTheBox() {
        for (long seed = 0; seed < 50; seed++) {
            for (double t = 0; t < 20000; t += 7.3) {
                double[] p = BookFloat.at(seed, t);
                assertTrue(Math.abs(p[0]) <= BookFloat.HALF_WIDTH - BookFloat.MARGIN + 1e-9);
                assertTrue(Math.abs(p[2]) <= BookFloat.HALF_WIDTH - BookFloat.MARGIN + 1e-9);
                assertTrue(p[1] >= BookFloat.MARGIN - 1e-9 && p[1] <= BookFloat.HEIGHT - BookFloat.MARGIN + 1e-9);
            }
        }
    }

    @Test
    void sameSeedSameSpot() {
        assertArrayEquals(BookFloat.at(42, 1234.5), BookFloat.at(42, 1234.5));
    }

    @Test
    void movesSmoothly() {
        double[] a = BookFloat.at(7, 100), b = BookFloat.at(7, 101);
        double d = Math.sqrt(Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2));
        assertTrue(d < 0.1, "under a tenth of a block a tick: " + d);
    }
}
