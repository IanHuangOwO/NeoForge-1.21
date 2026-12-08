package com.mamechin.enchantmod.balance;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The book level cap (author, 2026-11-22): whether it is on, and the most enchant levels, summed over all its enchants, a book of
 * each tier can hold (index = tier; a higher tier uses the last). File {@code items/books.json}.
 */
public record BooksBalance(boolean limitEnabled, List<Integer> maxLevels) {
    public static final BooksBalance DEFAULT = new BooksBalance(true, List.of(2, 4, 16));

    /** The cap of a book of {@code tier}, or -1 when the limit is off. */
    public int cap(int tier) {
        return limitEnabled ? maxLevels.get(Math.max(0, Math.min(tier, maxLevels.size() - 1))) : -1;
    }

    static BooksBalance parse(JsonObject o, Consumer<String> warn) {
        boolean enabled = DEFAULT.limitEnabled();
        if (o.has("limit_enabled")) {
            try {
                enabled = o.get("limit_enabled").getAsBoolean();
            } catch (RuntimeException ex) {
                warn.accept("books.limit_enabled ignored: needs true or false");
            }
        }
        List<Integer> caps = DEFAULT.maxLevels();
        if (o.has("max_levels")) {
            try {
                List<Integer> list = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("max_levels")) {
                    int v = e.getAsInt();
                    if (v < 1) throw new IllegalArgumentException("each cap needs to be 1 or more");
                    list.add(v);
                }
                if (list.isEmpty()) throw new IllegalArgumentException("empty");
                caps = List.copyOf(list);
            } catch (RuntimeException ex) {
                warn.accept("books.max_levels ignored: " + ex.getMessage());
            }
        }
        return new BooksBalance(enabled, caps);
    }
}
