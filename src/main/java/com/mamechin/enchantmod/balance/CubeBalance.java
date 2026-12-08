package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.child;
import static com.mamechin.enchantmod.balance.BalanceJson.integer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonObject;

/** An enchant cube: how many templates the press presses into it (1 to 6), and the highest level of one enchantment it carries. File {@code items/cubes.json}, by item id. */
public record CubeBalance(int capacity, int maxLevel) {
    static Map<String, CubeBalance> parseAll(JsonObject o, Consumer<String> warn) {
        Map<String, CubeBalance> out = new HashMap<>();
        for (String id : o.keySet()) {
            JsonObject c = child(o, id, "cubes", warn);
            if (c == null) continue;
            int capacity = integer(c, "capacity", -1, 1, "cubes." + id, warn), maxLevel = integer(c, "max_level", -1, 1, "cubes." + id, warn);
            if (capacity < 0 || maxLevel < 0) {
                warn.accept("cubes." + id + " ignored: needs capacity and max_level");
                continue;
            }
            out.put(id, new CubeBalance(Math.min(capacity, 6), maxLevel)); // the press has six template slots
        }
        return Map.copyOf(out);
    }
}
