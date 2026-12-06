package com.mamechin.enchantmod.multiblock.sphere;

import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.balance.SphereStructure;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * The sphere tiers' structures from their pattern files ({@code sphere/tier<n>.json}, {@link SphereStructure}; author, 2026-12-06).
 * A part block id that names no block falls back to glass for the shell and waxed copper for the rings; a stand cell whose block id
 * names no block is not checked. Changing a file while a sphere is formed only changes what its parts turn back into.
 */
public final class SphereTiers {
    /** Tier 0, 1 and 2: the three cores. */
    public static final int COUNT = Balance.SPHERE_TIERS;

    private SphereTiers() {}

    public static Balance.SphereTier tier(int tier) {
        return Balance.current().sphere().tier(tier);
    }

    public static SphereStructure structure(int tier) {
        return tier(tier).structure();
    }

    private static Block resolve(String id, Block fallback) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        Block block = key == null ? Blocks.AIR : BuiltInRegistries.BLOCK.get(key);
        return block == Blocks.AIR ? fallback : block;
    }

    /** The kinds of cell that turn into invisible parts when the sphere forms. */
    public static final List<SphereStructure.Kind> PART_KINDS = List.of(SphereStructure.Kind.SHELL, SphereStructure.Kind.RING, SphereStructure.Kind.FRAME);

    private static Block partFallback(SphereStructure.Kind kind) {
        return switch (kind) {
            case SHELL -> Blocks.GLASS;
            case FRAME -> Blocks.WAXED_CUT_COPPER;
            default -> Blocks.WAXED_COPPER_BLOCK;
        };
    }

    /** The block a part of {@code kind} turns back into: the block of the first such cell (used when its own cell cannot be found). */
    public static Block block(int tier, SphereStructure.Kind kind) {
        return resolve(structure(tier).firstBlock(kind), partFallback(kind));
    }

    /** The block the cell at {@code offset} (from the core) of {@code kind} needs, or the first such block when no cell is there. */
    public static Block block(int tier, SphereStructure.Kind kind, int dx, int dy, int dz) {
        for (SphereStructure.Cell c : offsets(tier, kind)) if (c.dx() == dx && c.dy() == dy && c.dz() == dz) return resolve(c.block(), partFallback(kind));
        return block(tier, kind);
    }

    /** The cells of {@code kind} of {@code tier} as offsets from the core. */
    public static List<SphereStructure.Cell> offsets(int tier, SphereStructure.Kind kind) {
        return structure(tier).of(kind);
    }

    /** The cells of {@code kind} of the sphere at {@code core} and the block each needs before it forms. */
    public static Map<BlockPos, Block> parts(BlockPos core, int tier, SphereStructure.Kind kind) {
        Map<BlockPos, Block> cells = new LinkedHashMap<>();
        for (SphereStructure.Cell c : offsets(tier, kind)) cells.put(core.offset(c.dx(), c.dy(), c.dz()), resolve(c.block(), partFallback(kind)));
        return cells;
    }

    /** The stand cells of the sphere at {@code core} and their blocks: they stay plain blocks when it forms. */
    public static Map<BlockPos, Block> stand(BlockPos core, int tier) {
        Map<BlockPos, Block> cells = new LinkedHashMap<>();
        for (SphereStructure.Cell c : structure(tier).of(SphereStructure.Kind.STAND)) {
            Block block = resolve(c.block(), Blocks.AIR);
            if (block != Blocks.AIR) cells.put(core.offset(c.dx(), c.dy(), c.dz()), block);
        }
        return cells;
    }

    /** The cells of the sphere at {@code core} that must be empty to form (author, 2026-12-06: only checked when forming). */
    public static List<BlockPos> air(BlockPos core, int tier) {
        List<BlockPos> cells = new ArrayList<>();
        for (SphereStructure.Cell c : structure(tier).of(SphereStructure.Kind.AIR)) cells.add(core.offset(c.dx(), c.dy(), c.dz()));
        return cells;
    }

    /** True when every stand cell of the sphere at {@code core} holds its block. */
    public static boolean standIntact(BlockGetter level, BlockPos core, int tier) {
        for (var cell : stand(core, tier).entrySet()) if (!level.getBlockState(cell.getKey()).is(cell.getValue())) return false;
        return true;
    }

    /** The box the whole structure of {@code tier} at {@code core} fills. */
    public static AABB bounds(BlockPos core, int tier) {
        SphereStructure s = structure(tier);
        int e = s.extent();
        return new AABB(core.getX() - e, core.getY() + s.minY(), core.getZ() - e, core.getX() + e + 1, core.getY() + s.maxY() + 1, core.getZ() + e + 1);
    }

    /** How far the sphere's rings reach from its core (its art is scaled to it). */
    public static int reach(int tier) {
        return structure(tier).ringRadius();
    }
}
