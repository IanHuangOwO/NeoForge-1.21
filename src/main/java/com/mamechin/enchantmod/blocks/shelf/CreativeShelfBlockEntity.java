package com.mamechin.enchantmod.blocks.shelf;

import com.mamechin.enchantmod.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds nothing; it exists so the sphere's scan, which reads the chunks' block entity lists, finds the creative bookshelf. */
public class CreativeShelfBlockEntity extends BlockEntity {
    /** Power of each of its books, and of any shelf list holding it: shown as ∞. */
    public static final int INFINITE = Integer.MAX_VALUE;

    public CreativeShelfBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CREATIVE_SHELF.get(), pos, state);
    }

    /** {@code power} for a message or readout: ∞ for {@link #INFINITE}. */
    public static Object display(int power) {
        return power == INFINITE ? "∞" : power;
    }
}
