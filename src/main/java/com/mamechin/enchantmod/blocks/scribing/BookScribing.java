package com.mamechin.enchantmod.blocks.scribing;

import java.util.List;

/**
 * The scribing table's book page rules (pure; author, 2026-12-08). Each book costs ink (millilitres set by the inkwell) and
 * experience levels (set by the quill); a batch scribes as many books as both cover. Each book rolls a rarity with the quill's odds,
 * then an enchant of that rarity; an enchant's rarity follows its vanilla weight.
 */
public final class BookScribing {
    private BookScribing() {}

    public static final int COMMON = 0, UNCOMMON = 1, RARE = 2, VERY_RARE = 3;
    public static final List<String> RARITY_NAMES = List.of("common", "uncommon", "rare", "very_rare");
    /** At most this many books go in the table's book slots. */
    public static final int MAX_BOOKS = 8;

    /** Inkwell uses spent on {@code books} books at {@code mlPerBook} each, rounded up to whole uses of {@code mlPerUse}. */
    public static int inkUses(int books, int mlPerBook, int mlPerUse) {
        return (books * mlPerBook + mlPerUse - 1) / mlPerUse;
    }

    /** How many of {@code books} books the ink and the player's levels pay for; {@code free} (creative) pays for all. */
    public static int affordable(int books, int inkUsesLeft, int mlPerBook, int mlPerUse, int levels, int xpPerBook, boolean free) {
        if (free) return books;
        int n = 0;
        while (n < books && inkUses(n + 1, mlPerBook, mlPerUse) <= inkUsesLeft && (long) (n + 1) * xpPerBook <= levels) n++;
        return n;
    }

    /** The rarity a roll in [0, sum of odds) lands on. */
    public static int rarity(List<Integer> odds, int roll) {
        for (int i = 0; i < odds.size(); i++) {
            roll -= odds.get(i);
            if (roll < 0) return i;
        }
        return odds.size() - 1;
    }

    public static int oddsTotal(List<Integer> odds) {
        return odds.stream().mapToInt(Integer::intValue).sum();
    }

    /** An enchantment's rarity from its vanilla weight: 10 and up common, 5 uncommon, 2 rare, 1 very rare. */
    public static int rarityOfWeight(int weight) {
        if (weight >= 10) return COMMON;
        if (weight >= 5) return UNCOMMON;
        if (weight >= 2) return RARE;
        return VERY_RARE;
    }
}
