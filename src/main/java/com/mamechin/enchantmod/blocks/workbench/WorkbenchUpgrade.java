package com.mamechin.enchantmod.blocks.workbench;

import java.util.List;

import com.mamechin.enchantmod.items.dust.DustRite;
import com.mamechin.enchantmod.registry.ModBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Lapis dust rite ({@link DustRite}): a crafting table and a loom side by side become the workbench (author, 2026-12-08).
 * Dust on either block works. The table faces the side of the pair the player stands on; the dust lands on both tops, half on each. When the
 * clicked block has the other kind on more than one side, the pair running across the player's view is taken first.
 */
public final class WorkbenchUpgrade {
    private WorkbenchUpgrade() {}

    public static DustRite.Plan plan(Level level, BlockPos pos, BlockState state, Player player) {
        Block other;
        if (state.is(Blocks.CRAFTING_TABLE)) other = Blocks.LOOM;
        else if (state.is(Blocks.LOOM)) other = Blocks.CRAFTING_TABLE;
        else return null;

        Direction toPartner = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!level.getBlockState(pos.relative(d)).is(other)) continue;
            boolean across = player == null || player.getDirection().getAxis() != d.getAxis();
            if (toPartner == null || across) toPartner = d;
            if (across) break;
        }
        if (toPartner == null) return null;

        BlockPos a = pos.immutable();
        BlockPos b = a.relative(toPartner);
        Vec3 middle = Vec3.atCenterOf(a).add(Vec3.atCenterOf(b)).scale(0.5);
        Direction facing = toPartner.getClockWise();
        if (player != null && player.position().subtract(middle).dot(Vec3.atLowerCornerOf(facing.getNormal())) < 0) {
            facing = facing.getOpposite(); // the front faces the player
        }
        // the half on the viewer's right is RIGHT (see WorkbenchBlock.partnerDirection)
        BlockPos left = b.equals(a.relative(facing.getCounterClockWise())) ? a : b;
        BlockPos right = left.equals(a) ? b : a;
        Block clicked = state.getBlock();
        Direction front = facing;

        return new DustRite.Plan(List.of(a, b), List.of(top(a), top(b)),
                l -> l.getBlockState(a).is(clicked) && l.getBlockState(b).is(other),
                l -> transform(l, left, right, front));
    }

    /** A block's top face, inset a little. */
    private static AABB top(BlockPos pos) {
        return new AABB(pos.getX() + 0.1, pos.getY() + 1.0, pos.getZ() + 0.1, pos.getX() + 0.9, pos.getY() + 1.0, pos.getZ() + 0.9);
    }

    private static void transform(ServerLevel level, BlockPos left, BlockPos right, Direction facing) {
        BlockState table = ModBlocks.WORKBENCH.get().defaultBlockState().setValue(WorkbenchBlock.FACING, facing);
        // the left half first: setting the right one then tells the left its partner is in place
        level.setBlock(left, table.setValue(WorkbenchBlock.PART, WorkbenchBlock.Part.LEFT), Block.UPDATE_ALL);
        level.setBlock(right, table.setValue(WorkbenchBlock.PART, WorkbenchBlock.Part.RIGHT), Block.UPDATE_ALL);
    }
}
