package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.child;
import static com.mamechin.enchantmod.balance.BalanceJson.integer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonObject;

/** What an inkwell spends when the scribing table scribes books: millilitres of ink per book (author, 2026-12-08). File {@code items/inkwells.json}, by item id. */
public record InkwellBalance(int mlPerBook) {
    static Map<String, InkwellBalance> parseAll(JsonObject o, Consumer<String> warn) {
        Map<String, InkwellBalance> out = new HashMap<>();
        for (String id : o.keySet()) {
            JsonObject w = child(o, id, "inkwells", warn);
            if (w == null) continue;
            int ml = integer(w, "ml_per_book", -1, 0, "inkwells." + id, warn);
            if (ml < 0) {
                warn.accept("inkwells." + id + " ignored: needs ml_per_book");
                continue;
            }
            out.put(id, new InkwellBalance(ml));
        }
        return Map.copyOf(out);
    }
}
