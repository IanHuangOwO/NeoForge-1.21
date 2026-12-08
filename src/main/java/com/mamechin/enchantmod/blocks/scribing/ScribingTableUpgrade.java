package com.mamechin.enchantmod.blocks.scribing;

import java.util.List;

import com.mamechin.enchantmod.items.dust.DustRite;
import com.mamechin.enchantmod.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Lapis dust rite ({@link DustRite}): a vanilla enchanting table becomes the scribing table (author, 2026-12-08), facing the player
 * who sprinkled the dust. The dust lands on its top.
 */
public final class ScribingTableUpgrade {
    private ScribingTableUpgrade() {}

    public static DustRite.Plan plan(Level level, BlockPos pos, BlockState state, Player player) {
        if (!state.is(Blocks.ENCHANTING_TABLE)) return null;
        BlockPos at = pos.immutable();
        double top = at.getY() + ScribingTableBlockEntity.TOP;
        AABB landing = new AABB(at.getX() + 0.1, top, at.getZ() + 0.1, at.getX() + 0.9, top, at.getZ() + 0.9);
        return new DustRite.Plan(List.of(at), List.of(landing), l -> l.getBlockState(at).is(Blocks.ENCHANTING_TABLE),
                l -> l.setBlockAndUpdate(at, ModBlocks.SCRIBING_TABLE.get().defaultBlockState().setValue(ScribingTableBlock.FACING, player.getDirection().getOpposite())));
    }
}
