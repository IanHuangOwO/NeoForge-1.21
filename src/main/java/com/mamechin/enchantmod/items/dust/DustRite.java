package com.mamechin.enchantmod.items.dust;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Something lapis dust turns into something else: a vanilla cauldron into the small cauldron, a crafting table and a loom into the
 * workbench, an enchanting table into the scribing table. {@link DustRites} plays the same show for every rite: the dust bursts from the hand onto {@link Plan#landings},
 * settles, and then {@link Plan#apply} runs if {@link Plan#stillThere} still holds.
 */
@FunctionalInterface
public interface DustRite {
    /** What happens when dust is used on this block, or null when this rite does not apply. */
    Plan plan(Level level, BlockPos pos, BlockState state, Player player);

    /**
     * @param cells      the blocks the rite changes; dust used on any of them while it runs is refused
     * @param landings   where the grains are aimed, shared evenly: each grain at a random point of one box. Keep each box flat: a
     *                   top face (zero height) or a side face (zero width), set on the block's surface so the grain hits it
     * @param stillThere checked every tick; the rite is dropped when the blocks were broken or changed meanwhile
     * @param apply      the change, run once the dust has settled
     */
    record Plan(List<BlockPos> cells, List<AABB> landings, Predicate<ServerLevel> stillThere, Consumer<ServerLevel> apply) {}
}
