package com.mamechin.enchantmod.blocks.cauldron;

import java.util.List;

import com.mamechin.enchantmod.items.dust.DustRite;
import com.mamechin.enchantmod.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Lapis dust rite ({@link DustRite}): a vanilla cauldron becomes the small cauldron (author, 2026-12-08). An empty cauldron gives an
 * empty one; a water cauldron keeps its water, a third of a bucket per level. Lava and powder snow cauldrons are left alone, since
 * the small cauldron cannot hold them. The dust lands on the cauldron's floor.
 */
public final class CauldronUpgrade {
    private CauldronUpgrade() {}

    public static DustRite.Plan plan(Level level, BlockPos pos, BlockState state, Player player) {
        if (!convertible(state)) return null;
        BlockPos at = pos.immutable();
        AABB floor = new AABB(at.getX() + 0.15, at.getY() + 0.3, at.getZ() + 0.15, at.getX() + 0.85, at.getY() + 0.3, at.getZ() + 0.85);
        return new DustRite.Plan(List.of(at), List.of(floor), l -> convertible(l.getBlockState(at)), l -> transform(l, at));
    }

    private static void transform(ServerLevel level, BlockPos pos) {
        BlockState old = level.getBlockState(pos);
        int waterMl = old.is(Blocks.WATER_CAULDRON) ? waterMl(old.getValue(LayeredCauldronBlock.LEVEL)) : 0;
        BlockState placed = ModBlocks.SMALL_CAULDRON.get().defaultBlockState()
                .setValue(CauldronTier0.HEATED, CauldronHeat.tier(level.getBlockState(pos.below())) > 0);
        level.setBlockAndUpdate(pos, placed);
        if (waterMl > 0 && level.getBlockEntity(pos) instanceof CauldronBlockEntity cauldron) {
            cauldron.fluidHandler.fill(new FluidStack(Fluids.WATER, waterMl), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private static boolean convertible(BlockState state) {
        return state.is(Blocks.CAULDRON) || state.is(Blocks.WATER_CAULDRON);
    }

    /** A vanilla cauldron holds one bucket in three levels. */
    static int waterMl(int vanillaLevel) {
        return vanillaLevel >= 3 ? CauldronBlockEntity.BATCH_ML : vanillaLevel * CauldronBlockEntity.BATCH_ML / 3;
    }
}
