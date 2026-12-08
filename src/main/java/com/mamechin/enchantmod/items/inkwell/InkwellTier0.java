package com.mamechin.enchantmod.items.inkwell;

import com.mamechin.enchantmod.balance.InkwellBalance;

import com.mamechin.enchantmod.registry.ModFluids;

public class InkwellTier0 extends EnchantInkwell {
    public InkwellTier0(Properties properties) {
        super(properties.durability(64), ModFluids.INK_TIER0.source(), new InkwellBalance(100));
    }
}
