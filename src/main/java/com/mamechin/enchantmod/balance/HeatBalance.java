package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.child;
import static com.mamechin.enchantmod.balance.BalanceJson.integer;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonObject;

/** A block that heats a cauldron standing on it: heat tier, and whether a block with a LIT property must be lit. File {@code cauldron/heat.json}, by block id. */
public record HeatBalance(int tier, boolean requiresLit) {
    static Map<String, HeatBalance> parseAll(JsonObject o, Consumer<String> warn) {
        Map<String, HeatBalance> out = new HashMap<>();
        for (String id : o.keySet()) {
            JsonObject h = child(o, id, "heat", warn);
            if (h == null) continue;
            int tier = integer(h, "tier", -1, 1, "heat." + id, warn);
            if (tier < 0) {
                warn.accept("heat." + id + " ignored: needs a tier");
                continue;
            }
            boolean lit = false;
            if (h.has("requires_lit")) {
                try {
                    lit = h.get("requires_lit").getAsBoolean();
                } catch (RuntimeException ex) {
                    warn.accept("heat." + id + ".requires_lit ignored: needs true or false");
                }
            }
            out.put(id.contains(":") ? id : "minecraft:" + id, new HeatBalance(tier, lit));
        }
        return Map.copyOf(out);
    }
}
