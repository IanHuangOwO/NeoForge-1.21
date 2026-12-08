package com.mamechin.enchantmod.multiblock.altar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mamechin.enchantmod.balance.AltarBalance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AltarStructureTest {
    private static AltarStructure shipped(int tier) {
        return AltarBalance.DEFAULT.tier(tier).structure();
    }

    private static Set<List<Integer>> keys(List<AltarStructure.Cell> cells) {
        Set<List<Integer>> set = new HashSet<>();
        for (AltarStructure.Cell c : cells) set.add(List.of(c.dx(), c.dy(), c.dz()));
        return set;
    }

    /** The shipped patterns, generated from the earlier radius rules (author, 2026-12-06): shell 1, 2, 3, rings one out, the stand. */
    @ParameterizedTest
    @CsvSource({"0, 18, 30, 2, 4", "1, 62, 42, 3, 5", "2, 98, 90, 4, 6"})
    void shippedSizes(int tier, int shell, int rings, int ringRadius, int extent) {
        AltarStructure s = shipped(tier);
        assertEquals(shell, s.of(AltarStructure.Kind.SHELL).size());
        assertEquals(rings, s.of(AltarStructure.Kind.RING).size());
        assertEquals(ringRadius, s.ringRadius());
        assertEquals(extent, s.extent());
        assertEquals(2, s.maxY() - ringRadius + 2, "top is the rings' top");
        // tiers 0 and 1 keep their stand as plain blocks; tier 2's art draws its stand, so there it is frame parts (author, 2026-12-06)
        assertFalse((tier == 2 ? s.of(AltarStructure.Kind.FRAME) : s.of(AltarStructure.Kind.STAND)).isEmpty());
        if (tier == 2) assertTrue(s.of(AltarStructure.Kind.STAND).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void shippedShellIsClosedAndFloatsInAir(int tier) {
        AltarStructure s = shipped(tier);
        Set<List<Integer>> shell = keys(s.of(AltarStructure.Kind.SHELL)), air = keys(s.of(AltarStructure.Kind.AIR));
        // closed: a flood fill from the core through face neighbours stays inside the shell, and all it reaches must be air
        Set<List<Integer>> seen = new HashSet<>(List.of(List.of(0, 0, 0)));
        ArrayDeque<List<Integer>> queue = new ArrayDeque<>(seen);
        int[][] faces = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        while (!queue.isEmpty()) {
            List<Integer> c = queue.poll();
            assertTrue(Math.abs(c.get(0)) < s.ringRadius() && Math.abs(c.get(1)) < s.ringRadius() && Math.abs(c.get(2)) < s.ringRadius(), "leaked to " + c);
            if (!c.equals(List.of(0, 0, 0))) assertTrue(air.contains(c), "inside not air at " + c);
            for (int[] f : faces) {
                List<Integer> n = List.of(c.get(0) + f[0], c.get(1) + f[1], c.get(2) + f[2]);
                if (!shell.contains(n) && seen.add(n)) queue.add(n);
            }
        }
        // under the lowest ring cell, down to the bottom layer: air
        for (int y = s.minY(); y < -s.ringRadius(); y++) assertTrue(air.contains(List.of(0, y, 0)), "air under the altar at " + y);
        Set<List<Integer>> all = new HashSet<>();
        for (AltarStructure.Cell c : s.cells()) assertTrue(all.add(List.of(c.dx(), c.dy(), c.dz())), "one cell listed twice");
    }

    @Test
    void parseErrors() {
        for (String bad : List.of(
                "{ \"layers\": [] }",
                "{ \"key\": { \"@\": \"core\" }, \"layers\": [ [ \"@\" ] ] }", // no parts
                "{ \"key\": { \"G\": { \"block\": \"glass\", \"part\": \"shell\" } }, \"layers\": [ [ \"G\" ] ] }", // no core
                "{ \"key\": { \"@\": \"core\", \"G\": { \"block\": \"glass\", \"part\": \"shell\" } }, \"layers\": [ [ \"G@@\" ] ] }",
                "{ \"key\": { \"@\": \"core\", \"G\": { \"block\": \"glass\", \"part\": \"shell\" } }, \"layers\": [ [ \"G@x\" ] ] }",
                "{ \"key\": { \"@\": \"core\", \"G\": { \"block\": \"glass\", \"part\": \"lid\" } }, \"layers\": [ [ \"G@\" ] ] }",
                "{ \"key\": { \"@\": \"core\", \"GG\": \"glass\" }, \"layers\": [ [ \"@\" ] ] }")) {
            assertThrows(IllegalArgumentException.class, () -> AltarStructure.parseText(bad), bad);
        }
    }

    @Test
    void layersRunBottomToTopRowsNorthToSouth() {
        AltarStructure s = AltarStructure.parseText("{ \"key\": { \"@\": \"core\", \" \": \"any\", \"S\": \"stone\", \"G\": { \"block\": \"glass\", \"part\": \"ring\" } }, "
                + "\"layers\": [ [ \"S \" ], [ \"@G\", \" S\" ] ] }");
        assertEquals(List.of(new AltarStructure.Cell(0, -1, 0, AltarStructure.Kind.STAND, "minecraft:stone"), new AltarStructure.Cell(1, 0, 0, AltarStructure.Kind.RING, "minecraft:glass"),
                new AltarStructure.Cell(1, 0, 1, AltarStructure.Kind.STAND, "minecraft:stone")), s.cells());
        assertEquals(1, s.ringRadius());
    }
}
