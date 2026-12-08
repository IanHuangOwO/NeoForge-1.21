package com.mamechin.enchantmod.balance;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mamechin.enchantmod.multiblock.altar.AltarStructure;

/**
 * The tunable numbers of the pedestal, the altar tiers, the enchant cubes, the quills, the inkwells, the printing press, the cauldron heat sources and the book level cap, read from data packs (pure). Each lives in
 * {@code data/<namespace>/enchantmod/} at the path in {@link #FILES}; every pack's copy is merged key by key in load order (objects
 * merge, anything else is replaced), so a pack changes single values. This is a trust boundary: a wrong value is dropped with a
 * warning and the default (the shipped number) is used. The server sends the merged files to clients, which parse them the same way.
 */
public record Balance(Pedestal pedestal, Altar altar, Map<String, Cube> cubes, Map<String, Quill> quills, Map<String, Inkwell> inkwells, Press press, Map<String, Heat> heat, Books books, Yggdrasil yggdrasil, Scribing scribing) {
    /** File name to its path under {@code data/<namespace>/enchantmod/}, grouped by feature. */
    public static final Map<String, String> FILES = Map.ofEntries(Map.entry("pedestal", "pedestal/pedestal.json"), Map.entry("cubes", "items/cubes.json"),
            Map.entry("quills", "items/quills.json"), Map.entry("inkwells", "items/inkwells.json"), Map.entry("press", "press/press.json"), Map.entry("heat", "cauldron/heat.json"),
            Map.entry("books", "items/books.json"), Map.entry("scribing", "scribing/scribing_table.json"), Map.entry("yggdrasil", "items/yggdrasil.json"), Map.entry("altar", "altar/altar.json"),
            Map.entry("altar_tier0", "altar/tier0.json"), Map.entry("altar_tier1", "altar/tier1.json"), Map.entry("altar_tier2", "altar/tier2.json"));

    /** How many altar tiers there are, each with its pattern file {@code altar_tier<n>}. */
    public static final int ALTAR_TIERS = 3;

    /** A scan cylinder: radius and the lowest and highest row, all relative to the block that scans (an altar core, or the pedestal). */
    public record Area(int radius, int minY, int maxY) {}

    /**
     * Spin timing in ticks (warm-up, cool-down, and the finale from the cube's shatter to the merge into the item), the longest one enchant charges, the area the pedestal's scan looks for a formed altar core in, the cost per
     * enchant level and how much it grows with each level, how many books one shelf gives, and the book weights: rarity name to power
     * per level, enchantment id to rarity name.
     */
    public record Pedestal(int rampUp, int rampDown, int finaleTicks, int drainTicksPerBook, int maxChargeTicks, Area altarSearch, int costPerLevel, double levelGrowth, int booksPerShelf,
            Map<String, Integer> rarities, Map<String, String> enchantments, String defaultRarity) {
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
    }

    /**
     * One tier of the altar (author, 2026-12-06: the altar is the pedestal's frame, three sizes): the area its scan links
     * bookshelves in and its bound allays work in, and its structure, read from its pattern file ({@link AltarStructure}; author,
     * 2026-12-06: stored as JSON instead of computed from radii, with the empty cells required to be air).
     */
    public record AltarTier(Area scan, AltarStructure structure) {}

    /** The altar tiers (index = tier) and how many allays one altar can bind (-1 = no limit). */
    public record Altar(List<AltarTier> tiers, int maxAllays) {
        /** The numbers of {@code tier}; a tier past the list uses the last. */
        public AltarTier tier(int tier) {
            return tiers.get(Math.max(0, Math.min(tier, tiers.size() - 1)));
        }
    }

    /** An enchant cube: how many templates the press presses into it (1 to 6), and the highest level of one enchantment it carries. */
    public record Cube(int capacity, int maxLevel) {}

    /**
     * What a quill does when the scribing table scribes books (author, 2026-12-08): the experience levels each book costs and the
     * odds, in any whole numbers, of each rarity (common, uncommon, rare, very rare) a book rolls.
     */
    public record Quill(int xpPerBook, List<Integer> rarityOdds) {
        public Quill {
            rarityOdds = List.copyOf(rarityOdds);
        }
    }

    /** What an inkwell spends when the scribing table scribes books: millilitres of ink per book (author, 2026-12-08). */
    public record Inkwell(int mlPerBook) {}

    /** A block that heats a cauldron standing on it: heat tier, and whether a block with a LIT property must be lit. */
    public record Heat(int tier, boolean requiresLit) {}

    /**
     * The book level cap (author, 2026-11-22): whether it is on, and the most enchant levels, summed over all its enchants, a book of
     * each tier can hold (index = tier; a higher tier uses the last).
     */
    public record Books(boolean limitEnabled, List<Integer> maxLevels) {
        /** The cap of a book of {@code tier}, or -1 when the limit is off. */
        public int cap(int tier) {
            return limitEnabled ? maxLevels.get(Math.max(0, Math.min(tier, maxLevels.size() - 1))) : -1;
        }
    }

    /**
     * A Yggdrasil growth stage (author, 2026-11-23): its name (lang key {@code item.enchantmod.yggdrasil.<name>}), the age it starts at,
     * the XP points each year of growth costs, the XP points each enchant power a refill adds costs, and the seconds between refill checks.
     */
    public record Stage(String name, int age, int yearCost, int xpPerPower, int checkSeconds) {}

    /** The Yggdrasil: game ticks per year of age, and its stages in rising age, the first at 0. */
    public record Yggdrasil(int ticksPerYear, List<Stage> stages) {
        /** The index of the stage a tree of {@code age} years is in. */
        public int index(int age) {
            int i = 0;
            while (i + 1 < stages.size() && stages.get(i + 1).age() <= age) i++;
            return i;
        }

        public Stage stage(int age) {
            return stages.get(index(age));
        }
    }

    /** Ticks the press takes per template (the stroke animation is played to fit). */
    public record Press(int ticksPerTemplate) {}

    /**
     * The scribing table's pace for one book (author, 2026-12-08: about 4 s): ticks to fly down onto the table, to open, per rarity
     * step of the shine (common, then up to the rolled rarity), and to hold the final colour before it drops.
     */
    public record Scribing(int flyTicks, int openTicks, int stepTicks, int holdTicks) {
        /** Ticks one book takes from leaving the air to dropping, for a rarity of 0 (common) to 3 (very rare). */
        public int bookTicks(int rarity) {
            return flyTicks + openTicks + (rarity + 1) * stepTicks + holdTicks;
        }
    }

    public static final Pedestal DEFAULT_PEDESTAL = new Pedestal(60, 40, 80, 100, 1200, new Area(16, -15, 15), 2, 1.19, 6, Map.of(), Map.of(), "");
    public static final Altar DEFAULT_ALTAR = new Altar(List.of(new AltarTier(new Area(8, -13, 13), bundled(0)), new AltarTier(new Area(16, -15, 15), bundled(1)),
            new AltarTier(new Area(32, -17, 17), bundled(2))), -1);

    /** The shipped pattern of {@code tier}, read from the mod's own resources; {@link AltarStructure#EMPTY} if it cannot be read. */
    private static AltarStructure bundled(int tier) {
        try (var in = Balance.class.getResourceAsStream("/data/enchantmod/enchantmod/" + FILES.get("altar_tier" + tier))) {
            if (in == null) return AltarStructure.EMPTY;
            return AltarStructure.parse(JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (Exception ex) {
            return AltarStructure.EMPTY;
        }
    }
    public static final Press DEFAULT_PRESS = new Press(20);
    public static final Scribing DEFAULT_SCRIBING = new Scribing(20, 10, 22, 10);
    public static final Books DEFAULT_BOOKS = new Books(true, List.of(2, 4, 16));
    public static final Yggdrasil DEFAULT_YGGDRASIL = new Yggdrasil(24000, List.of(new Stage("seed", 0, 7, 50, 120), new Stage("sprout", 10, 10, 40, 90),
            new Stage("sapling", 50, 15, 30, 60), new Stage("young_tree", 150, 25, 22, 40), new Stage("elder_tree", 400, 40, 15, 25),
            new Stage("yggdrasil", 1000, 60, 10, 2)));
    public static final Balance DEFAULT = new Balance(DEFAULT_PEDESTAL, DEFAULT_ALTAR, Map.of(), Map.of(), Map.of(), DEFAULT_PRESS, Map.of(), DEFAULT_BOOKS, DEFAULT_YGGDRASIL, DEFAULT_SCRIBING);

    private static volatile Balance current = DEFAULT;

    public static Balance current() {
        return current;
    }

    public static void install(Balance balance) {
        current = balance;
    }

    /** The cube's numbers from cubes.json, or {@code fallback} (the item's own) when it is not listed. */
    public Cube cube(String itemId, Cube fallback) {
        return cubes.getOrDefault(itemId, fallback);
    }

    public Quill quill(String itemId, Quill fallback) {
        return quills.getOrDefault(itemId, fallback);
    }

    public Inkwell inkwell(String itemId, Inkwell fallback) {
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
        return new Balance(pedestal(object(files.get("pedestal"), "pedestal", warn), warn), altar(object(files.get("altar"), "altar", warn), files, warn), cubes(object(files.get("cubes"), "cubes", warn), warn),
                quills(object(files.get("quills"), "quills", warn), warn), inkwells(object(files.get("inkwells"), "inkwells", warn), warn), press(object(files.get("press"), "press", warn), warn),
                heat(object(files.get("heat"), "heat", warn), warn), books(object(files.get("books"), "books", warn), warn),
                yggdrasil(object(files.get("yggdrasil"), "yggdrasil", warn), warn), scribing(object(files.get("scribing"), "scribing", warn), warn));
    }

    private static JsonObject object(String text, String name, Consumer<String> warn) {
        if (text == null) return new JsonObject();
        try {
            return JsonParser.parseString(text).getAsJsonObject();
        } catch (RuntimeException ex) {
            warn.accept(name + ".json ignored: " + ex.getMessage());
            return new JsonObject();
        }
    }

    /** An int field of {@code o}, at least {@code min}, or {@code fallback} (with a warning when present but wrong). */
    private static int integer(JsonObject o, String key, int fallback, int min, String where, Consumer<String> warn) {
        if (o == null || !o.has(key)) return fallback;
        try {
            int v = o.get(key).getAsInt();
            if (v >= min) return v;
        } catch (RuntimeException ignored) {
        }
        warn.accept(where + "." + key + " ignored: needs a whole number of " + min + " or more");
        return fallback;
    }

    /** A number field of {@code o}, at least {@code min}, or {@code fallback} (with a warning when present but wrong). */
    private static double number(JsonObject o, String key, double fallback, double min, String where, Consumer<String> warn) {
        if (o == null || !o.has(key)) return fallback;
        try {
            double v = o.get(key).getAsDouble();
            if (v >= min && Double.isFinite(v)) return v;
        } catch (RuntimeException ignored) {
        }
        warn.accept(where + "." + key + " ignored: needs a number of " + min + " or more");
        return fallback;
    }

    private static JsonObject child(JsonObject o, String key, String where, Consumer<String> warn) {
        if (!o.has(key)) return null;
        if (o.get(key).isJsonObject()) return o.getAsJsonObject(key);
        warn.accept(where + "." + key + " ignored: needs an object");
        return null;
    }

    private static Pedestal pedestal(JsonObject o, Consumer<String> warn) {
        Pedestal d = DEFAULT_PEDESTAL;
        JsonObject spin = child(o, "spin", "pedestal", warn), cost = child(o, "cost", "pedestal", warn);
        int rampUp = integer(spin, "ramp_up_ticks", d.rampUp(), 1, "pedestal.spin", warn);
        int rampDown = integer(spin, "ramp_down_ticks", d.rampDown(), 1, "pedestal.spin", warn);
        int finaleTicks = integer(spin, "finale_ticks", d.finaleTicks(), 20, "pedestal.spin", warn);
        int drainTicksPerBook = integer(o, "drain_ticks_per_book", d.drainTicksPerBook(), 1, "pedestal", warn);
        int maxChargeTicks = integer(o, "max_charge_ticks", d.maxChargeTicks(), 1, "pedestal", warn);
        int costPerLevel = integer(cost, "power_per_level", d.costPerLevel(), 0, "pedestal.cost", warn);
        double levelGrowth = number(cost, "level_growth", d.levelGrowth(), 1, "pedestal.cost", warn);
        int booksPerShelf = integer(o, "books_per_shelf", d.booksPerShelf(), 1, "pedestal", warn);
        Area altarSearch = d.altarSearch();
        if (o.has("altar_search")) {
            try {
                altarSearch = area(o.get("altar_search"));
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
        return new Pedestal(rampUp, rampDown, finaleTicks, drainTicksPerBook, maxChargeTicks, altarSearch, costPerLevel, levelGrowth, booksPerShelf, Map.copyOf(rarities), Map.copyOf(enchantments), defaultRarity);
    }

    /** A scan cylinder from {@code {"radius", "min_y", "max_y"}}; the radius is capped at 32 (a scan reads the block entities of the chunks the area touches). */
    private static Area area(JsonElement e) {
        JsonObject a = e.getAsJsonObject();
        if (!a.has("radius") || !a.has("min_y") || !a.has("max_y")) throw new IllegalArgumentException("needs radius, min_y and max_y");
        int radius = a.get("radius").getAsInt(), minY = a.get("min_y").getAsInt(), maxY = a.get("max_y").getAsInt();
        if (radius < 0) throw new IllegalArgumentException("negative radius");
        if (maxY < minY) throw new IllegalArgumentException("max_y below min_y");
        return new Area(Math.min(radius, 32), minY, maxY);
    }

    /** {@code altar.json} gives each tier's scan area ({@code tiers}, a tier past the list uses the last) and the allay limit; each tier's structure is its own file. */
    private static Altar altar(JsonObject o, Map<String, String> files, Consumer<String> warn) {
        Altar d = DEFAULT_ALTAR;
        int maxAllays = integer(o, "max_allays", d.maxAllays(), -1, "altar", warn);
        List<Area> scans = d.tiers().stream().map(AltarTier::scan).toList();
        if (o.has("tiers")) {
            try {
                List<Area> list = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("tiers")) {
                    JsonObject t = e.getAsJsonObject();
                    if (!t.has("scan")) throw new IllegalArgumentException("each tier needs a scan area");
                    list.add(area(t.get("scan")));
                }
                if (list.isEmpty()) throw new IllegalArgumentException("empty");
                scans = List.copyOf(list);
            } catch (RuntimeException ex) {
                warn.accept("altar.tiers ignored: " + ex.getMessage());
            }
        }
        List<AltarTier> tiers = new ArrayList<>();
        for (int tier = 0; tier < ALTAR_TIERS; tier++) {
            AltarStructure structure = d.tier(tier).structure();
            String name = "altar_tier" + tier, text = files.get(name);
            if (text != null) {
                try {
                    structure = AltarStructure.parse(JsonParser.parseString(text).getAsJsonObject());
                } catch (RuntimeException ex) {
                    warn.accept(FILES.get(name) + " ignored: " + ex.getMessage());
                }
            }
            tiers.add(new AltarTier(scans.get(Math.min(tier, scans.size() - 1)), structure));
        }
        return new Altar(List.copyOf(tiers), maxAllays);
    }

    private static Map<String, Cube> cubes(JsonObject o, Consumer<String> warn) {
        Map<String, Cube> out = new HashMap<>();
        for (String id : o.keySet()) {
            JsonObject c = child(o, id, "cubes", warn);
            if (c == null) continue;
            int capacity = integer(c, "capacity", -1, 1, "cubes." + id, warn), maxLevel = integer(c, "max_level", -1, 1, "cubes." + id, warn);
            if (capacity < 0 || maxLevel < 0) {
                warn.accept("cubes." + id + " ignored: needs capacity and max_level");
                continue;
            }
            out.put(id, new Cube(Math.min(capacity, 6), maxLevel)); // the press has six template slots
        }
        return Map.copyOf(out);
    }

    private static Map<String, Quill> quills(JsonObject o, Consumer<String> warn) {
        Map<String, Quill> out = new HashMap<>();
        for (String id : o.keySet()) {
            JsonObject q = child(o, id, "quills", warn);
            if (q == null) continue;
            int xp = integer(q, "xp_levels_per_book", -1, 0, "quills." + id, warn);
            List<Integer> odds = rarityOdds(q, "quills." + id, warn);
            if (xp < 0 || odds == null) {
                warn.accept("quills." + id + " ignored: needs xp_levels_per_book and rarity_odds");
                continue;
            }
            out.put(id, new Quill(xp, odds));
        }
        return Map.copyOf(out);
    }

    /** Four whole numbers of 0 or more, not all 0: the odds of common, uncommon, rare and very rare; null when missing or wrong. */
    private static List<Integer> rarityOdds(JsonObject q, String where, Consumer<String> warn) {
        if (!q.has("rarity_odds")) return null;
        try {
            var array = q.getAsJsonArray("rarity_odds");
            List<Integer> odds = new java.util.ArrayList<>();
            for (JsonElement e : array) odds.add(e.getAsInt());
            if (odds.size() == 4 && odds.stream().allMatch(v -> v >= 0) && odds.stream().mapToInt(Integer::intValue).sum() > 0) return odds;
        } catch (RuntimeException ignored) {
        }
        warn.accept(where + ".rarity_odds ignored: needs four whole numbers of 0 or more, not all 0");
        return null;
    }

    private static Map<String, Inkwell> inkwells(JsonObject o, Consumer<String> warn) {
        Map<String, Inkwell> out = new HashMap<>();
        for (String id : o.keySet()) {
            JsonObject w = child(o, id, "inkwells", warn);
            if (w == null) continue;
            int ml = integer(w, "ml_per_book", -1, 0, "inkwells." + id, warn);
            if (ml < 0) {
                warn.accept("inkwells." + id + " ignored: needs ml_per_book");
                continue;
            }
            out.put(id, new Inkwell(ml));
        }
        return Map.copyOf(out);
    }

    private static Map<String, Heat> heat(JsonObject o, Consumer<String> warn) {
        Map<String, Heat> out = new HashMap<>();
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
            out.put(id.contains(":") ? id : "minecraft:" + id, new Heat(tier, lit));
        }
        return Map.copyOf(out);
    }

    private static Books books(JsonObject o, Consumer<String> warn) {
        boolean enabled = DEFAULT_BOOKS.limitEnabled();
        if (o.has("limit_enabled")) {
            try {
                enabled = o.get("limit_enabled").getAsBoolean();
            } catch (RuntimeException ex) {
                warn.accept("books.limit_enabled ignored: needs true or false");
            }
        }
        List<Integer> caps = DEFAULT_BOOKS.maxLevels();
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
        return new Books(enabled, caps);
    }

    private static Yggdrasil yggdrasil(JsonObject o, Consumer<String> warn) {
        Yggdrasil d = DEFAULT_YGGDRASIL;
        int ticksPerYear = integer(o, "ticks_per_year", d.ticksPerYear(), 1, "yggdrasil", warn);
        List<Stage> stages = d.stages();
        if (o.has("stages")) {
            try {
                List<Stage> list = new ArrayList<>();
                for (JsonElement e : o.getAsJsonArray("stages")) {
                    JsonObject s = e.getAsJsonObject();
                    Stage stage = new Stage(s.get("name").getAsString(), s.get("age").getAsInt(), s.get("year_cost").getAsInt(),
                            s.get("xp_per_power").getAsInt(), s.get("check_seconds").getAsInt());
                    if (stage.yearCost() < 0 || stage.xpPerPower() < 0 || stage.checkSeconds() < 1) throw new IllegalArgumentException(stage.name() + " has a negative cost or a check under 1 second");
                    if (list.isEmpty() ? stage.age() != 0 : stage.age() <= list.get(list.size() - 1).age()) throw new IllegalArgumentException("ages must start at 0 and rise");
                    list.add(stage);
                }
                if (list.isEmpty()) throw new IllegalArgumentException("empty");
                stages = List.copyOf(list);
            } catch (RuntimeException ex) {
                warn.accept("yggdrasil.stages ignored: " + ex.getMessage());
            }
        }
        return new Yggdrasil(ticksPerYear, stages);
    }

    private static Scribing scribing(JsonObject o, Consumer<String> warn) {
        Scribing d = DEFAULT_SCRIBING;
        return new Scribing(integer(o, "fly_ticks", d.flyTicks(), 1, "scribing", warn), integer(o, "open_ticks", d.openTicks(), 1, "scribing", warn),
                integer(o, "step_ticks", d.stepTicks(), 1, "scribing", warn), integer(o, "hold_ticks", d.holdTicks(), 0, "scribing", warn));
    }

    private static Press press(JsonObject o, Consumer<String> warn) {
        return new Press(integer(o, "ticks_per_template", DEFAULT_PRESS.ticksPerTemplate(), 1, "press", warn));
    }
}
