package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.integer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mamechin.enchantmod.multiblock.altar.AltarStructure;

/**
 * The altar tiers (index = tier) and how many allays one altar can bind (-1 = no limit). {@code altar/altar.json} gives each tier's
 * scan area ({@code tiers}, a tier past the list uses the last) and the allay limit; each tier's structure is its own file
 * ({@code altar/tier<n>.json}).
 */
public record AltarBalance(List<Tier> tiers, int maxAllays) {
    /**
     * One tier of the altar (author, 2026-12-06: the altar is the pedestal's frame, three sizes): the area its scan links
     * bookshelves in and its bound allays work in, and its structure, read from its pattern file ({@link AltarStructure}; author,
     * 2026-12-06: stored as JSON instead of computed from radii, with the empty cells required to be air).
     */
    public record Tier(Balance.Area scan, AltarStructure structure) {}

    public static final AltarBalance DEFAULT = new AltarBalance(List.of(new Tier(new Balance.Area(8, -13, 13), bundled(0)),
            new Tier(new Balance.Area(16, -15, 15), bundled(1)), new Tier(new Balance.Area(32, -17, 17), bundled(2))), -1);

    /** The numbers of {@code tier}; a tier past the list uses the last. */
    public Tier tier(int tier) {
        return tiers.get(Math.max(0, Math.min(tier, tiers.size() - 1)));
    }

    /**
     * The shipped pattern of {@code tier}, read from the mod's own resources; {@link AltarStructure#EMPTY} if it cannot be read. The path
     * is spelled out here (as in {@link Balance#FILES}) so that building {@link #DEFAULT} does not start {@link Balance}'s own setup,
     * which needs {@link #DEFAULT}.
     */
    private static AltarStructure bundled(int tier) {
        try (var in = AltarBalance.class.getResourceAsStream("/data/enchantmod/enchantmod/altar/tier" + tier + ".json")) {
            if (in == null) return AltarStructure.EMPTY;
            return AltarStructure.parse(JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (Exception ex) {
            return AltarStructure.EMPTY;
        }
    }

    static AltarBalance parse(JsonObject o, Map<String, String> files, Consumer<String> warn) {
        AltarBalance d = DEFAULT;
        int maxAllays = integer(o, "max_allays", d.maxAllays(), -1, "altar", warn);
        List<Balance.Area> scans = d.tiers().stream().map(Tier::scan).toList();
        if (o.has("tiers")) {
            try {
                List<Balance.Area> list = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("tiers")) {
                    JsonObject t = e.getAsJsonObject();
                    if (!t.has("scan")) throw new IllegalArgumentException("each tier needs a scan area");
                    list.add(BalanceJson.area(t.get("scan")));
                }
                if (list.isEmpty()) throw new IllegalArgumentException("empty");
                scans = List.copyOf(list);
            } catch (RuntimeException ex) {
                warn.accept("altar.tiers ignored: " + ex.getMessage());
            }
        }
        List<Tier> tiers = new ArrayList<>();
        for (int tier = 0; tier < Balance.ALTAR_TIERS; tier++) {
            AltarStructure structure = d.tier(tier).structure();
            String name = "altar_tier" + tier, text = files.get(name);
            if (text != null) {
                try {
                    structure = AltarStructure.parse(JsonParser.parseString(text).getAsJsonObject());
                } catch (RuntimeException ex) {
                    warn.accept(Balance.FILES.get(name) + " ignored: " + ex.getMessage());
                }
            }
            tiers.add(new Tier(scans.get(Math.min(tier, scans.size() - 1)), structure));
        }
        return new AltarBalance(List.copyOf(tiers), maxAllays);
    }
}
