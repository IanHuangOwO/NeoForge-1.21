package com.mamechin.enchantmod.items.quill;

import java.util.List;

import com.mamechin.enchantmod.balance.Balance;

public class QuillTier0 extends EnchantQuill {
    public QuillTier0(Properties properties) {
        super(properties.durability(128), new Balance.Quill(1, List.of(60, 30, 9, 1)));
    }
}
