package com.mamechin.enchantmod.blocks.scribing;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class BookScribingTest {
    @Test
    void inkIsRoundedUpToWholeUses() {
        assertEquals(10, BookScribing.inkUses(1, 100, 10));
        assertEquals(8, BookScribing.inkUses(1, 75, 10));
        assertEquals(15, BookScribing.inkUses(2, 75, 10));
        assertEquals(0, BookScribing.inkUses(0, 75, 10));
    }

    @Test
    void scribesWhatInkAndLevelsCover() {
        assertEquals(6, BookScribing.affordable(10, 64, 100, 10, 100, 1, false), "a full tier 0 inkwell covers six books");
        assertEquals(2, BookScribing.affordable(10, 256, 50, 10, 10, 5, false), "ten levels at five a book");
        assertEquals(0, BookScribing.affordable(10, 9, 100, 10, 30, 1, false));
        assertEquals(10, BookScribing.affordable(10, 0, 100, 10, 0, 5, true), "creative pays nothing");
        assertEquals(3, BookScribing.affordable(3, 1000, 100, 10, 1000, 1, false), "never more than the books there are");
    }

    @Test
    void rarityFollowsTheOdds() {
        List<Integer> odds = List.of(60, 30, 9, 1);
        assertEquals(BookScribing.COMMON, BookScribing.rarity(odds, 0));
        assertEquals(BookScribing.COMMON, BookScribing.rarity(odds, 59));
        assertEquals(BookScribing.UNCOMMON, BookScribing.rarity(odds, 60));
        assertEquals(BookScribing.RARE, BookScribing.rarity(odds, 98));
        assertEquals(BookScribing.VERY_RARE, BookScribing.rarity(odds, 99));
        assertEquals(BookScribing.RARE, BookScribing.rarity(List.of(0, 0, 5, 0), 3), "a zero chance is skipped");
    }

    @Test
    void enchantRarityFromWeight() {
        assertEquals(BookScribing.COMMON, BookScribing.rarityOfWeight(10));
        assertEquals(BookScribing.UNCOMMON, BookScribing.rarityOfWeight(5));
        assertEquals(BookScribing.RARE, BookScribing.rarityOfWeight(2));
        assertEquals(BookScribing.VERY_RARE, BookScribing.rarityOfWeight(1));
    }
}
