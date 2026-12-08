package com.mamechin.enchantmod.balance;

import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Reading balance values from JSON: a wrong value is dropped with a warning and the default kept. */
final class BalanceJson {
    private BalanceJson() {}

    static JsonObject object(String text, String name, Consumer<String> warn) {
        if (text == null) return new JsonObject();
        try {
            return JsonParser.parseString(text).getAsJsonObject();
        } catch (RuntimeException ex) {
            warn.accept(name + ".json ignored: " + ex.getMessage());
            return new JsonObject();
        }
    }

    /** An int field of {@code o}, at least {@code min}, or {@code fallback} (with a warning when present but wrong). */
    static int integer(JsonObject o, String key, int fallback, int min, String where, Consumer<String> warn) {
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
    static double number(JsonObject o, String key, double fallback, double min, String where, Consumer<String> warn) {
        if (o == null || !o.has(key)) return fallback;
        try {
            double v = o.get(key).getAsDouble();
            if (v >= min && Double.isFinite(v)) return v;
        } catch (RuntimeException ignored) {
        }
        warn.accept(where + "." + key + " ignored: needs a number of " + min + " or more");
        return fallback;
    }

    static JsonObject child(JsonObject o, String key, String where, Consumer<String> warn) {
        if (!o.has(key)) return null;
        if (o.get(key).isJsonObject()) return o.getAsJsonObject(key);
        warn.accept(where + "." + key + " ignored: needs an object");
        return null;
    }

    /** A scan cylinder from {@code {"radius", "min_y", "max_y"}}; the radius is capped at 32 (a scan reads the block entities of the chunks the area touches). */
    static Balance.Area area(JsonElement e) {
        JsonObject a = e.getAsJsonObject();
        if (!a.has("radius") || !a.has("min_y") || !a.has("max_y")) throw new IllegalArgumentException("needs radius, min_y and max_y");
        int radius = a.get("radius").getAsInt(), minY = a.get("min_y").getAsInt(), maxY = a.get("max_y").getAsInt();
        if (radius < 0) throw new IllegalArgumentException("negative radius");
        if (maxY < minY) throw new IllegalArgumentException("max_y below min_y");
        return new Balance.Area(Math.min(radius, 32), minY, maxY);
    }
}
