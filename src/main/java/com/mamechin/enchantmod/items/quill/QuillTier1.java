package com.mamechin.enchantmod.items.quill;

import java.util.List;

import com.mamechin.enchantmod.balance.QuillBalance;

public class QuillTier1 extends EnchantQuill {
    public QuillTier1(Properties properties) {
        super(properties.durability(256), new QuillBalance(3, List.of(40, 35, 20, 5)));
    }
}
