package com.mamechin.enchantmod.items.inkwell;

import com.mamechin.enchantmod.balance.Balance;

import com.mamechin.enchantmod.registry.ModFluids;

public class InkwellTier1 extends EnchantInkwell {
    public InkwellTier1(Properties properties) {
        super(properties.durability(128), ModFluids.INK_TIER1.source(), new Balance.Inkwell(75));
    }
}
