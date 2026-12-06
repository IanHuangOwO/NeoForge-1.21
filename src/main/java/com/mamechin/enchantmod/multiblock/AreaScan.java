package com.mamechin.enchantmod.multiblock;

import java.util.ArrayList;
import java.util.List;

import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.blocks.pedestal.PedestalPower;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

/** Finds block entities in a scan cylinder round a block (the altar's shelf scan, the pedestal's altar search). */
public final class AreaScan {
    private AreaScan() {}

    /**
     * The block entities in {@code area} round {@code origin}, read from the block entity lists of the loaded chunks it touches
     * (shelves and cores all have one), so even a radius 32 area costs a few dozen chunk lookups instead of a hundred thousand cells.
     * Chunks that are not loaded are skipped, never loaded. Server thread only.
     */
    public static List<BlockEntity> blockEntitiesIn(Level level, BlockPos origin, Balance.Area area) {
        int r = area.radius(), x = origin.getX(), y = origin.getY(), z = origin.getZ();
        List<BlockEntity> out = new ArrayList<>();
        for (int cx = (x - r) >> 4; cx <= (x + r) >> 4; cx++) {
            for (int cz = (z - r) >> 4; cz <= (z + r) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    if (!be.isRemoved() && PedestalPower.inArea(area, pos.getX() - x, pos.getY() - y, pos.getZ() - z)) out.add(be);
                }
            }
        }
        return out;
    }
}
