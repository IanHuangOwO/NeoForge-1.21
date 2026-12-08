package com.mamechin.enchantmod.items.quill;

import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.balance.QuillBalance;
import com.mamechin.enchantmod.blocks.pedestal.PedestalBlock;
import com.mamechin.enchantmod.multiblock.altar.AltarCoreBlock;
import com.mamechin.enchantmod.multiblock.altar.AltarPartBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;

/**
 * Base for every quill tier. Behavior shared by all quills goes here. The quill's book numbers (experience per book and rarity odds)
 * are used by the scribing table; the old rite with a book in the other hand was replaced by it (author, 2026-12-08).
 */
public class EnchantQuill extends Item {
    private final QuillBalance scribe;

    public EnchantQuill(Properties properties, QuillBalance scribe) {
        super(properties);
        this.scribe = scribe;
    }

    /** Vanilla skips a block's click when the player sneaks with an item in hand; the pedestal and a formed altar need shift and a quill to scan. */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        var block = level.getBlockState(pos).getBlock();
        return block instanceof PedestalBlock || block instanceof AltarCoreBlock || block instanceof AltarPartBlock;
    }

    /** The book numbers for this stack, from {@code quills.json} by item id, else the numbers it is registered with; the one place to read a custom enchant on the quill when there is one. */
    public QuillBalance scribe(ItemStack quill) {
        return Balance.current().quill(BuiltInRegistries.ITEM.getKey(this).toString(), scribe);
    }

    /** Spend one use of the given stack. Breaks it at 0 durability. */
    public void wear(ItemStack stack, LivingEntity user, EquipmentSlot slot) {
        stack.hurtAndBreak(1, user, slot);
    }
}
