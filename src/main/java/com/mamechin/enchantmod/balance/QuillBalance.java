package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.child;
import static com.mamechin.enchantmod.balance.BalanceJson.integer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * What a quill does when the scribing table scribes books (author, 2026-12-08): the experience levels each book costs and the
 * odds, in any whole numbers, of each rarity (common, uncommon, rare, very rare) a book rolls. File {@code items/quills.json}, by item id.
 */
public record QuillBalance(int xpPerBook, List<Integer> rarityOdds) {
    public QuillBalance {
        rarityOdds = List.copyOf(rarityOdds);
    }

    static Map<String, QuillBalance> parseAll(JsonObject o, Consumer<String> warn) {
        Map<String, QuillBalance> out = new HashMap<>();
        for (String id : o.keySet()) {
            JsonObject q = child(o, id, "quills", warn);
            if (q == null) continue;
            int xp = integer(q, "xp_levels_per_book", -1, 0, "quills." + id, warn);
            List<Integer> odds = rarityOdds(q, "quills." + id, warn);
            if (xp < 0 || odds == null) {
                warn.accept("quills." + id + " ignored: needs xp_levels_per_book and rarity_odds");
                continue;
            }
            out.put(id, new QuillBalance(xp, odds));
        }
        return Map.copyOf(out);
    }

    /** Four whole numbers of 0 or more, not all 0: the odds of common, uncommon, rare and very rare; null when missing or wrong. */
    private static List<Integer> rarityOdds(JsonObject q, String where, Consumer<String> warn) {
        if (!q.has("rarity_odds")) return null;
        try {
            var array = q.getAsJsonArray("rarity_odds");
            List<Integer> odds = new ArrayList<>();
            for (JsonElement e : array) odds.add(e.getAsInt());
            if (odds.size() == 4 && odds.stream().allMatch(v -> v >= 0) && odds.stream().mapToInt(Integer::intValue).sum() > 0) return odds;
        } catch (RuntimeException ignored) {
        }
        warn.accept(where + ".rarity_odds ignored: needs four whole numbers of 0 or more, not all 0");
        return null;
    }
}
