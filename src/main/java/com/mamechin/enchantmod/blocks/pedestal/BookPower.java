package com.mamechin.enchantmod.blocks.pedestal;

import java.util.List;

import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.balance.PedestalBalance;
import com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity;
import com.mamechin.enchantmod.registry.ModDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;

/** Enchant power of books and shelves, which the pedestal draws from (moved out of {@link PedestalBlockEntity}). */
public final class BookPower {
    private BookPower() {}

    /** A book's enchant power less what a pedestal has already drawn from it. */
    public static int remaining(ItemStack stack) {
        return Math.max(0, of(stack) - stack.getOrDefault(ModDataComponents.SPENT_POWER.get(), 0));
    }

    /** Enchant power of a book: the sum over its stored enchants of level times the enchantment's weight ({@code pedestal.json}). */
    public static int of(ItemStack stack) {
        ItemEnchantments stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored == null) return 0;
        PedestalBalance table = Balance.current().pedestal();
        int sum = 0;
        for (var e : stored.entrySet()) {
            String id = e.getKey().unwrapKey().map(k -> k.location().toString()).orElse("");
            sum += e.getIntValue() * table.weight(id);
        }
        return sum;
    }

    /** Enchant power left in the books on {@code shelves}; {@link CreativeShelfBlockEntity#INFINITE} when a creative bookshelf is among them. */
    public static int onShelves(Level level, List<BlockPos> shelves) {
        long sum = 0;
        for (BlockPos pos : shelves) {
            if (!level.isLoaded(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof CreativeShelfBlockEntity) return CreativeShelfBlockEntity.INFINITE;
            if (!(be instanceof ChiseledBookShelfBlockEntity shelf)) continue;
            for (int slot = 0; slot < shelf.getContainerSize(); slot++) sum += remaining(shelf.getItem(slot));
        }
        return (int) Math.min(sum, CreativeShelfBlockEntity.INFINITE - 1);
    }
}
