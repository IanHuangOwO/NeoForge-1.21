package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.child;
import static com.mamechin.enchantmod.balance.BalanceJson.integer;
import static com.mamechin.enchantmod.balance.BalanceJson.number;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Spin timing in ticks (warm-up, cool-down, and the finale from the cube's shatter to the merge into the item), the longest one enchant charges, the area the pedestal's scan looks for a formed altar core in, the cost per
 * enchant level and how much it grows with each level, how many books one shelf gives, and the book weights: rarity name to power
 * per level, enchantment id to rarity name. File {@code pedestal/pedestal.json}.
 */
public record PedestalBalance(int rampUp, int rampDown, int finaleTicks, int drainTicksPerBook, int maxChargeTicks, Balance.Area altarSearch, int costPerLevel, double levelGrowth, int booksPerShelf,
        Map<String, Integer> rarities, Map<String, String> enchantments, String defaultRarity) {
    public static final PedestalBalance DEFAULT = new PedestalBalance(60, 40, 80, 100, 1200, new Balance.Area(16, -15, 15), 2, 1.19, 6, Map.of(), Map.of(), "");

    /** Power per level of the enchantment {@code id} ("namespace:path"): its rarity's weight, else the default rarity's, else 1. */
    public int weight(String id) {
        Integer w = rarities.get(enchantments.getOrDefault(id, defaultRarity));
        if (w == null) w = rarities.get(defaultRarity);
        return w == null ? 1 : w;
    }

    /** The most one enchant can cost, so that a cube's enchants always add up within an int. */
    private static final int MAX_COST = 10_000_000;

    /**
     * Power it takes to apply {@code id} at {@code level}, rounded up: level x rarity weight x growth^(level - 1) x the cost per level
     * (author, 2026-12-04: exponential, Efficiency XXV about 100 player levels of XP; what a book gives stays linear).
     */
    public int cost(String id, int level) {
        if (level <= 0) return 0;
        double cost = (double) level * weight(id) * costPerLevel * Math.pow(levelGrowth, level - 1);
        return (int) Math.min(MAX_COST, Math.ceil(cost - 1e-9));
    }

    static PedestalBalance parse(JsonObject o, Consumer<String> warn) {
        PedestalBalance d = DEFAULT;
        JsonObject spin = child(o, "spin", "pedestal", warn), cost = child(o, "cost", "pedestal", warn);
        int rampUp = integer(spin, "ramp_up_ticks", d.rampUp(), 1, "pedestal.spin", warn);
        int rampDown = integer(spin, "ramp_down_ticks", d.rampDown(), 1, "pedestal.spin", warn);
        int finaleTicks = integer(spin, "finale_ticks", d.finaleTicks(), 20, "pedestal.spin", warn);
        int drainTicksPerBook = integer(o, "drain_ticks_per_book", d.drainTicksPerBook(), 1, "pedestal", warn);
        int maxChargeTicks = integer(o, "max_charge_ticks", d.maxChargeTicks(), 1, "pedestal", warn);
        int costPerLevel = integer(cost, "power_per_level", d.costPerLevel(), 0, "pedestal.cost", warn);
        double levelGrowth = number(cost, "level_growth", d.levelGrowth(), 1, "pedestal.cost", warn);
        int booksPerShelf = integer(o, "books_per_shelf", d.booksPerShelf(), 1, "pedestal", warn);
        Balance.Area altarSearch = d.altarSearch();
        if (o.has("altar_search")) {
            try {
                altarSearch = BalanceJson.area(o.get("altar_search"));
            } catch (RuntimeException ex) {
                warn.accept("pedestal.altar_search ignored: " + ex.getMessage());
            }
        }

        Map<String, Integer> rarities = new HashMap<>();
        JsonObject r = child(o, "rarities", "pedestal", warn);
        if (r != null) {
            for (String name : r.keySet()) {
                int w = integer(r, name, -1, 0, "pedestal.rarities", warn);
                if (w >= 0) rarities.put(name, w);
            }
        }
        String defaultRarity = "";
        if (o.has("default_rarity")) {
            try {
                defaultRarity = o.get("default_rarity").getAsString();
            } catch (RuntimeException ex) {
                warn.accept("pedestal.default_rarity ignored: needs a rarity name");
            }
        }
        Map<String, String> enchantments = new HashMap<>();
        JsonObject en = child(o, "enchantments", "pedestal", warn);
        if (en != null) {
            for (Map.Entry<String, JsonElement> e : en.entrySet()) {
                String id = e.getKey().contains(":") ? e.getKey() : "minecraft:" + e.getKey();
                try {
                    String rarity = e.getValue().getAsString();
                    if (!rarities.containsKey(rarity)) warn.accept("pedestal.enchantments." + id + " has unknown rarity " + rarity + "; it uses the default");
                    enchantments.put(id, rarity);
                } catch (RuntimeException ex) {
                    warn.accept("pedestal.enchantments." + id + " ignored: needs a rarity name");
                }
            }
        }
        if (!defaultRarity.isEmpty() && !rarities.containsKey(defaultRarity)) warn.accept("pedestal.default_rarity " + defaultRarity + " is unknown; unlisted enchantments are worth 1");
        return new PedestalBalance(rampUp, rampDown, finaleTicks, drainTicksPerBook, maxChargeTicks, altarSearch, costPerLevel, levelGrowth, booksPerShelf, Map.copyOf(rarities), Map.copyOf(enchantments), defaultRarity);
    }
}
