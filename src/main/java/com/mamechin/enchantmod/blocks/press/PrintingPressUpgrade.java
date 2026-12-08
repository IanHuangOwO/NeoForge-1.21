package com.mamechin.enchantmod.blocks.press;

import java.util.List;

import com.mamechin.enchantmod.items.dust.DustRite;
import com.mamechin.enchantmod.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/**
 * Lapis dust rite ({@link DustRite}): a sticky piston pointing up with an anvil on it becomes the printing press (author,
 * 2026-12-08). Dust on either block works; any anvil (plain, chipped or damaged) counts, and the piston must be retracted. The dust
 * lands on both blocks: half on the anvil's face, half on the piston's side facing the player, where it sticks.
 */
public final class PrintingPressUpgrade {
    private PrintingPressUpgrade() {}

    public static DustRite.Plan plan(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos lower;
        if (isPiston(state)) lower = pos.immutable();
        else if (state.is(BlockTags.ANVIL)) lower = pos.below().immutable();
        else return null;
        BlockPos upper = lower.above();
        if (!matches(level, lower, upper)) return null;

        AABB anvilTop = new AABB(upper.getX() + 0.25, upper.getY() + 1.0, upper.getZ() + 0.25, upper.getX() + 0.75, upper.getY() + 1.0, upper.getZ() + 0.75);
        Direction side = player == null ? Direction.NORTH : player.getDirection().getOpposite(); // the piston side facing the player
        return new DustRite.Plan(List.of(lower, upper), List.of(anvilTop, sideFace(lower, side)), l -> matches(l, lower, upper), l -> transform(l, lower, upper));
    }

    /** A block's side face on the given side, inset a little: grains hit it and stick. */
    private static AABB sideFace(BlockPos pos, Direction side) {
        double x = pos.getX() + 0.5 + side.getStepX() * 0.5;
        double z = pos.getZ() + 0.5 + side.getStepZ() * 0.5;
        double wx = side.getStepX() == 0 ? 0.4 : 0;
        double wz = side.getStepZ() == 0 ? 0.4 : 0;
        return new AABB(x - wx, pos.getY() + 0.15, z - wz, x + wx, pos.getY() + 0.85, z + wz);
    }

    private static boolean isPiston(BlockState state) {
        return state.is(Blocks.STICKY_PISTON) && state.getValue(PistonBaseBlock.FACING) == Direction.UP && !state.getValue(PistonBaseBlock.EXTENDED);
    }

    private static boolean matches(Level level, BlockPos lower, BlockPos upper) {
        return isPiston(level.getBlockState(lower)) && level.getBlockState(upper).is(BlockTags.ANVIL);
    }

    private static void transform(ServerLevel level, BlockPos lower, BlockPos upper) {
        BlockState press = ModBlocks.PRINTING_PRESS.get().defaultBlockState();
        // the lower half first: setting the upper one then tells the lower its partner is in place
        level.setBlock(lower, press.setValue(PrintingPressBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
        level.setBlock(upper, press.setValue(PrintingPressBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }
}
