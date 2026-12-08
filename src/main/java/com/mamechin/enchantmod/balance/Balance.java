package com.mamechin.enchantmod.balance;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The tunable numbers of the pedestal, the altar tiers, the enchant cubes, the quills, the inkwells, the printing press, the cauldron heat sources and the book level cap, read from data packs (pure). Each lives in
 * {@code data/<namespace>/enchantmod/} at the path in {@link #FILES}; every pack's copy is merged key by key in load order (objects
 * merge, anything else is replaced), so a pack changes single values. This is a trust boundary: a wrong value is dropped with a
 * warning and the default (the shipped number) is used. The server sends the merged files to clients, which parse them the same way.
 * Each feature's numbers and parser are in their own record ({@code PedestalBalance}, {@code AltarBalance}, ...).
 */
public record Balance(PedestalBalance pedestal, AltarBalance altar, Map<String, CubeBalance> cubes, Map<String, QuillBalance> quills, Map<String, InkwellBalance> inkwells,
        PressBalance press, Map<String, HeatBalance> heat, BooksBalance books, YggdrasilBalance yggdrasil, ScribingBalance scribing) {
    /** File name to its path under {@code data/<namespace>/enchantmod/}, grouped by feature. */
    public static final Map<String, String> FILES = Map.ofEntries(Map.entry("pedestal", "pedestal/pedestal.json"), Map.entry("cubes", "items/cubes.json"),
            Map.entry("quills", "items/quills.json"), Map.entry("inkwells", "items/inkwells.json"), Map.entry("press", "press/press.json"), Map.entry("heat", "cauldron/heat.json"),
            Map.entry("books", "items/books.json"), Map.entry("scribing", "scribing/scribing_table.json"), Map.entry("yggdrasil", "items/yggdrasil.json"), Map.entry("altar", "altar/altar.json"),
            Map.entry("altar_tier0", "altar/tier0.json"), Map.entry("altar_tier1", "altar/tier1.json"), Map.entry("altar_tier2", "altar/tier2.json"));

    /** How many altar tiers there are, each with its pattern file {@code altar_tier<n>}. */
    public static final int ALTAR_TIERS = 3;

    /** A scan cylinder: radius and the lowest and highest row, all relative to the block that scans (an altar core, or the pedestal). */
    public record Area(int radius, int minY, int maxY) {}

    public static final Balance DEFAULT = new Balance(PedestalBalance.DEFAULT, AltarBalance.DEFAULT, Map.of(), Map.of(), Map.of(), PressBalance.DEFAULT, Map.of(),
            BooksBalance.DEFAULT, YggdrasilBalance.DEFAULT, ScribingBalance.DEFAULT);

    private static volatile Balance current = DEFAULT;

    public static Balance current() {
        return current;
    }

    public static void install(Balance balance) {
        current = balance;
    }

    /** The cube's numbers from cubes.json, or {@code fallback} (the item's own) when it is not listed. */
    public CubeBalance cube(String itemId, CubeBalance fallback) {
        return cubes.getOrDefault(itemId, fallback);
    }

    public QuillBalance quill(String itemId, QuillBalance fallback) {
        return quills.getOrDefault(itemId, fallback);
    }

    public InkwellBalance inkwell(String itemId, InkwellBalance fallback) {
        return inkwells.getOrDefault(itemId, fallback);
    }

    /** Merges the copies of one file, lowest priority first, into one JSON text; a copy that is not a JSON object is skipped. */
    public static String merge(List<String> copies, Consumer<String> warn) {
        JsonObject out = new JsonObject();
        for (String text : copies) {
            try {
                mergeInto(out, JsonParser.parseString(text).getAsJsonObject());
            } catch (RuntimeException ex) {
                warn.accept("a copy was ignored: " + ex.getMessage());
            }
        }
        return out.toString();
    }

    private static void mergeInto(JsonObject into, JsonObject from) {
        for (Map.Entry<String, JsonElement> e : from.entrySet()) {
            JsonElement old = into.get(e.getKey());
            if (old != null && old.isJsonObject() && e.getValue().isJsonObject()) mergeInto(old.getAsJsonObject(), e.getValue().getAsJsonObject());
            else into.add(e.getKey(), e.getValue().deepCopy());
        }
    }

    /** Parses the merged files (name to JSON text, names as the keys of {@link #FILES}); a missing file or value keeps its default. */
    public static Balance parse(Map<String, String> files, Consumer<String> warn) {
        return new Balance(PedestalBalance.parse(file(files, "pedestal", warn), warn), AltarBalance.parse(file(files, "altar", warn), files, warn),
                CubeBalance.parseAll(file(files, "cubes", warn), warn), QuillBalance.parseAll(file(files, "quills", warn), warn),
                InkwellBalance.parseAll(file(files, "inkwells", warn), warn), PressBalance.parse(file(files, "press", warn), warn),
                HeatBalance.parseAll(file(files, "heat", warn), warn), BooksBalance.parse(file(files, "books", warn), warn),
                YggdrasilBalance.parse(file(files, "yggdrasil", warn), warn), ScribingBalance.parse(file(files, "scribing", warn), warn));
    }

    private static JsonObject file(Map<String, String> files, String name, Consumer<String> warn) {
        return BalanceJson.object(files.get(name), name, warn);
    }
}
