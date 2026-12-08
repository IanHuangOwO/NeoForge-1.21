package com.mamechin.enchantmod.balance;

import java.util.function.Consumer;

import com.google.gson.JsonObject;

/** Ticks the press takes per template (the stroke animation is played to fit). File {@code press/press.json}. */
public record PressBalance(int ticksPerTemplate) {
    public static final PressBalance DEFAULT = new PressBalance(20);

    static PressBalance parse(JsonObject o, Consumer<String> warn) {
        return new PressBalance(BalanceJson.integer(o, "ticks_per_template", DEFAULT.ticksPerTemplate(), 1, "press", warn));
    }
}
