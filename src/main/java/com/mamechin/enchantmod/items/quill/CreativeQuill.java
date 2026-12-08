package com.mamechin.enchantmod.items.quill;

import java.util.List;

import com.mamechin.enchantmod.balance.QuillBalance;
import com.mamechin.enchantmod.multiblock.GuidedCoreBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;

/**
 * Creative-tab quill (author, 2026-12-05): works as any quill, never wears out, and shift and right click on an unformed altar core
 * builds the rest of the structure ({@link GuidedCoreBlockEntity#use}).
 */
public class CreativeQuill extends EnchantQuill {
    public CreativeQuill(Properties properties) {
        super(properties.stacksTo(1), new QuillBalance(0, List.of(20, 35, 30, 15)));
    }

    /** Sneaking skips the core's click unless the item asks for it, as the pedestal scan does. */
    @Override
    public boolean doesSneakBypassUse(ItemStack stack, LevelReader level, BlockPos pos, Player player) {
        return super.doesSneakBypassUse(stack, level, pos, player) || level.getBlockEntity(pos) instanceof GuidedCoreBlockEntity;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
