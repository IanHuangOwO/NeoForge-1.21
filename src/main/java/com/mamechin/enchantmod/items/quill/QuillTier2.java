package com.mamechin.enchantmod.items.quill;

import java.util.List;

import com.mamechin.enchantmod.balance.Balance;

public class QuillTier2 extends EnchantQuill {
    public QuillTier2(Properties properties) {
        super(properties.durability(512), new Balance.Quill(5, List.of(20, 35, 30, 15)));
    }
}
