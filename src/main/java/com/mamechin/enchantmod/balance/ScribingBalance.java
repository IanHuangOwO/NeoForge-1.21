package com.mamechin.enchantmod.balance;

import static com.mamechin.enchantmod.balance.BalanceJson.integer;

import java.util.function.Consumer;

import com.google.gson.JsonObject;

/**
 * The scribing table's pace for one book (author, 2026-12-08: about 4 s): ticks to fly down onto the table, to open, per rarity
 * step of the shine (common, then up to the rolled rarity), and to hold the final colour before it drops. File
 * {@code scribing/scribing_table.json}.
 */
public record ScribingBalance(int flyTicks, int openTicks, int stepTicks, int holdTicks) {
    public static final ScribingBalance DEFAULT = new ScribingBalance(20, 10, 22, 10);

    /** Ticks one book takes from leaving the air to dropping, for a rarity of 0 (common) to 3 (very rare). */
    public int bookTicks(int rarity) {
        return flyTicks + openTicks + (rarity + 1) * stepTicks + holdTicks;
    }

    static ScribingBalance parse(JsonObject o, Consumer<String> warn) {
        ScribingBalance d = DEFAULT;
        return new ScribingBalance(integer(o, "fly_ticks", d.flyTicks(), 1, "scribing", warn), integer(o, "open_ticks", d.openTicks(), 1, "scribing", warn),
                integer(o, "step_ticks", d.stepTicks(), 1, "scribing", warn), integer(o, "hold_ticks", d.holdTicks(), 0, "scribing", warn));
    }
}
