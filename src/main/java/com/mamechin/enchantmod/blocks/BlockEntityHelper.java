package com.mamechin.enchantmod.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.items.IItemHandler;

/** Small helpers our block and block entity classes share. */
public final class BlockEntityHelper {
    private BlockEntityHelper() {}

    /**
     * {@code ticker} when {@code actual} is the block entity type it was written for, else null. A copy of vanilla's
     * {@code BaseEntityBlock.createTickerHelper}: our blocks cannot extend {@code BaseEntityBlock} (the cauldron extends
     * {@code AbstractCauldronBlock}, and {@code BaseEntityBlock} renders its block invisible).
     */
    @SuppressWarnings("unchecked")
    public static <E extends BlockEntity, A extends BlockEntity> BlockEntityTicker<A> ticker(BlockEntityType<A> actual, BlockEntityType<E> expected,
            BlockEntityTicker<? super E> ticker) {
        return actual == expected ? (BlockEntityTicker<A>) ticker : null;
    }

    /** Drops every stack in {@code items} at {@code pos}, as a broken container does. */
    public static void drop(Level level, BlockPos pos, IItemHandler items) {
        for (int i = 0; i < items.getSlots(); i++) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
    }
}
