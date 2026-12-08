package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.integer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** The Yggdrasil: game ticks per year of age, and its stages in rising age, the first at 0. File {@code items/yggdrasil.json}. */
public record YggdrasilBalance(int ticksPerYear, List<Stage> stages) {
    /**
     * A Yggdrasil growth stage (author, 2026-11-23): its name (lang key {@code item.enchantmod.yggdrasil.<name>}), the age it starts at,
     * the XP points each year of growth costs, the XP points each enchant power a refill adds costs, and the seconds between refill checks.
     */
    public record Stage(String name, int age, int yearCost, int xpPerPower, int checkSeconds) {}

    public static final YggdrasilBalance DEFAULT = new YggdrasilBalance(24000, List.of(new Stage("seed", 0, 7, 50, 120), new Stage("sprout", 10, 10, 40, 90),
            new Stage("sapling", 50, 15, 30, 60), new Stage("young_tree", 150, 25, 22, 40), new Stage("elder_tree", 400, 40, 15, 25),
            new Stage("yggdrasil", 1000, 60, 10, 2)));

    /** The index of the stage a tree of {@code age} years is in. */
    public int index(int age) {
        int i = 0;
        while (i + 1 < stages.size() && stages.get(i + 1).age() <= age) i++;
        return i;
    }

    public Stage stage(int age) {
        return stages.get(index(age));
    }

    static YggdrasilBalance parse(JsonObject o, Consumer<String> warn) {
        YggdrasilBalance d = DEFAULT;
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
        return new YggdrasilBalance(ticksPerYear, stages);
    }
}
