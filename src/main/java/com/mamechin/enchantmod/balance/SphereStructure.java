package com.mamechin.enchantmod.balance;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * The shape of one Armillary sphere tier, read from a pattern file (pure; author, 2026-12-06: the three structures are stored as JSON,
 * not computed from radii). {@code layers} run bottom to top; in a layer the rows run north to south and the characters west to east.
 * {@code key} maps each character to {@code "core"} (exactly one in the pattern; the cells are offsets from it), {@code "air"} (must
 * be empty to form), {@code "any"} (not checked), a block id (a stand block: stays as it is when the sphere forms), or
 * {@code {"block": id, "part": "shell" | "ring" | "frame"}} (turns into an invisible sphere part, drawn by the sphere's art, when it forms;
 * {@code frame} for the stand when the art draws it, author 2026-12-06 for tier 2's pylons and ring).
 */
public final class SphereStructure {
    /** Shell, ring and frame cells turn into invisible sphere parts when the sphere forms; stand cells stay as they are. */
    public enum Kind { SHELL, RING, FRAME, STAND, AIR }

    /** One checked cell: its offset from the core, what it is, and its block id (empty for air). */
    public record Cell(int dx, int dy, int dz, Kind kind, String block) {}

    /** No cells: never forms. Used when a tier's file is missing and the shipped one cannot be read. */
    public static final SphereStructure EMPTY = new SphereStructure(List.of());

    /** The most cells a pattern may span on each axis. */
    public static final int MAX_SIZE = 33;

    private final List<Cell> cells;
    private final Map<Kind, List<Cell>> byKind = new EnumMap<>(Kind.class);
    private final int ringRadius, extent, minY, maxY;

    public SphereStructure(List<Cell> cells) {
        this.cells = List.copyOf(cells);
        for (Kind kind : Kind.values()) byKind.put(kind, this.cells.stream().filter(c -> c.kind() == kind).toList());
        List<Cell> round = byKind.get(Kind.RING).isEmpty() ? byKind.get(Kind.SHELL) : byKind.get(Kind.RING);
        this.ringRadius = round.stream().mapToInt(c -> (int) Math.round(Math.sqrt(c.dx() * c.dx() + c.dy() * c.dy() + c.dz() * c.dz()))).max().orElse(0);
        this.extent = this.cells.stream().mapToInt(c -> Math.max(Math.abs(c.dx()), Math.abs(c.dz()))).max().orElse(0);
        this.minY = this.cells.stream().mapToInt(Cell::dy).min().orElse(0);
        this.maxY = this.cells.stream().mapToInt(Cell::dy).max().orElse(0);
    }

    public List<Cell> cells() {
        return cells;
    }

    public List<Cell> of(Kind kind) {
        return byKind.get(kind);
    }

    /** A structure forms only when it has sphere parts. */
    public boolean formable() {
        return !of(Kind.SHELL).isEmpty() || !of(Kind.RING).isEmpty();
    }

    /** How far the outer part cells (the rings, else the shell) are from the core: the sphere's art is scaled to it. */
    public int ringRadius() {
        return ringRadius;
    }

    /** How far the structure reaches sideways from the core, and its lowest and highest layer relative to the core. */
    public int extent() {
        return extent;
    }

    public int minY() {
        return minY;
    }

    public int maxY() {
        return maxY;
    }

    /** The block of the first cell of {@code kind}, or empty: what a sphere part of that kind drops. */
    public String firstBlock(Kind kind) {
        return of(kind).isEmpty() ? "" : of(kind).get(0).block();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SphereStructure s && s.cells.equals(cells);
    }

    @Override
    public int hashCode() {
        return cells.hashCode();
    }

    @Override
    public String toString() {
        return "SphereStructure[" + cells.size() + " cells]";
    }

    private record Entry(Kind kind, String block, boolean core) {}

    /** Reads a pattern file's text; throws {@link IllegalArgumentException} with the reason when it is wrong. */
    public static SphereStructure parseText(String text) {
        try {
            return parse(com.google.gson.JsonParser.parseString(text).getAsJsonObject());
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(ex.getMessage(), ex);
        }
    }

    /** Reads a pattern file; throws {@link IllegalArgumentException} with the reason when it is wrong. */
    public static SphereStructure parse(JsonObject o) {
        if (!o.has("key") || !o.get("key").isJsonObject()) throw new IllegalArgumentException("needs a key object");
        if (!o.has("layers") || !o.get("layers").isJsonArray()) throw new IllegalArgumentException("needs a layers array");
        Map<Character, Entry> key = new HashMap<>();
        for (var e : o.getAsJsonObject("key").entrySet()) {
            if (e.getKey().length() != 1) throw new IllegalArgumentException("key '" + e.getKey() + "' must be one character");
            key.put(e.getKey().charAt(0), entry(e.getKey(), e.getValue()));
        }
        JsonArray layers = o.getAsJsonArray("layers");
        if (layers.isEmpty() || layers.size() > MAX_SIZE) throw new IllegalArgumentException("needs 1 to " + MAX_SIZE + " layers");
        List<int[]> at = new ArrayList<>();
        List<Entry> what = new ArrayList<>();
        int[] core = null;
        for (int y = 0; y < layers.size(); y++) {
            JsonArray rows = layers.get(y).getAsJsonArray();
            if (rows.size() > MAX_SIZE) throw new IllegalArgumentException("layer " + y + " has more than " + MAX_SIZE + " rows");
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z).getAsString();
                if (row.length() > MAX_SIZE) throw new IllegalArgumentException("layer " + y + " row " + z + " is longer than " + MAX_SIZE);
                for (int x = 0; x < row.length(); x++) {
                    Entry entry = key.get(row.charAt(x));
                    if (entry == null) throw new IllegalArgumentException("'" + row.charAt(x) + "' in layer " + y + " row " + z + " is not in the key");
                    if (entry.core()) {
                        if (core != null) throw new IllegalArgumentException("more than one core");
                        core = new int[] {x, y, z};
                    } else if (entry.kind() != null) {
                        at.add(new int[] {x, y, z});
                        what.add(entry);
                    }
                }
            }
        }
        if (core == null) throw new IllegalArgumentException("no core");
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < at.size(); i++) {
            int[] p = at.get(i);
            cells.add(new Cell(p[0] - core[0], p[1] - core[1], p[2] - core[2], what.get(i).kind(), what.get(i).block()));
        }
        SphereStructure structure = new SphereStructure(cells);
        if (!structure.formable()) throw new IllegalArgumentException("has no shell or ring part");
        return structure;
    }

    private static Entry entry(String name, JsonElement value) {
        if (value.isJsonObject()) {
            JsonObject v = value.getAsJsonObject();
            if (!v.has("block") || !v.has("part")) throw new IllegalArgumentException("key '" + name + "' needs block and part");
            Kind kind = switch (v.get("part").getAsString()) {
                case "shell" -> Kind.SHELL;
                case "ring" -> Kind.RING;
                case "frame" -> Kind.FRAME;
                default -> throw new IllegalArgumentException("key '" + name + "' part must be shell, ring or frame");
            };
            return new Entry(kind, id(v.get("block").getAsString()), false);
        }
        String s = value.getAsString();
        return switch (s) {
            case "core" -> new Entry(null, "", true);
            case "air" -> new Entry(Kind.AIR, "", false);
            case "any" -> new Entry(null, "", false);
            default -> new Entry(Kind.STAND, id(s), false);
        };
    }

    /** A block id, with {@code minecraft:} added when it has no namespace. Whether the block exists is checked where it is used. */
    private static String id(String id) {
        return id.contains(":") ? id : "minecraft:" + id;
    }
}
