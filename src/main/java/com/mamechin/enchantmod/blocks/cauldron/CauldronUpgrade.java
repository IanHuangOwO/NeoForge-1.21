package com.mamechin.enchantmod.blocks.cauldron;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.mamechin.enchantmod.registry.ModBlocks;
import com.mamechin.enchantmod.registry.ModItems;
import com.mamechin.enchantmod.registry.ModParticles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Lapis dust used on a vanilla cauldron turns it into the small cauldron (author, 2026-12-08). The dust is sprinkled in first and
 * settles: one burst of grains flies in an arc from the hand of the player who used it (from above the cauldron if that player is gone)
 * and land on its floor. Then the enchant effect plays and the cauldron changes (author, 2026-12-08). An empty cauldron gives an empty one; a water
 * cauldron keeps its water, a third of a bucket per level. Lava and powder snow cauldrons are left alone, since the small cauldron
 * cannot hold them. A change still waiting when the server stops is lost, and so is its dust.
 */
public final class CauldronUpgrade {
    private CauldronUpgrade() {}

    /** Ticks from the use to the change, so the dust has landed and faded. */
    static final int TRANSFORM_TICKS = 40;

    /** Grains thrown in the one burst. */
    static final int BURST_GRAINS = 80;
    /** Downward pull on a grain, in blocks per tick per tick; the client particle uses the same, so the aim is exact. */
    public static final double SPRINKLE_GRAVITY = 0.03;
    /** Farthest the player may stand for the dust to come from their hand. */
    static final double HAND_RANGE = 8.0;

    private static final class Pending {
        final ServerLevel level;
        final BlockPos pos;
        final UUID player; // null when no player used it
        final InteractionHand hand;
        int age;

        Pending(ServerLevel level, BlockPos pos, UUID player, InteractionHand hand) {
            this.level = level;
            this.pos = pos;
            this.player = player;
            this.hand = hand;
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(CauldronUpgrade::onUse);
        NeoForge.EVENT_BUS.addListener(CauldronUpgrade::onTick);
    }

    private static void onUse(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK) return;
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.LAPIS_DUST.get())) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!convertible(level.getBlockState(pos))) return;

        if (level instanceof ServerLevel server) {
            if (pending(server, pos)) {
                event.cancelWithResult(ItemInteractionResult.CONSUME); // already sprinkled: keep the dust
                return;
            }
            Player player = event.getPlayer();
            PENDING.add(new Pending(server, pos.immutable(), player == null ? null : player.getUUID(), event.getHand()));
            if (event.getPlayer() == null || !event.getPlayer().getAbilities().instabuild) stack.shrink(1);
        }
        event.cancelWithResult(ItemInteractionResult.sidedSuccess(level.isClientSide));
    }

    private static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Iterator<Pending> it = PENDING.iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            if (p.level != level) continue;
            p.age++;
            if (!level.isLoaded(p.pos) || !convertible(level.getBlockState(p.pos))) { // broken or changed meanwhile
                it.remove();
                continue;
            }
            if (p.age == 1) burst(level, p);
            if (p.age >= TRANSFORM_TICKS) {
                transform(level, p.pos);
                it.remove();
            }
        }
    }

    /**
     * A handful of grains thrown at once from the hand toward the bowl. Each is aimed at a point on the floor, then nudged so the
     * cloud spreads out; a few land on the rim or just outside.
     */
    private static void burst(ServerLevel level, Pending p) {
        BlockPos pos = p.pos;
        Vec3 from = handPosition(level, p);
        for (int i = 0; i < BURST_GRAINS; i++) {
            Vec3 start = from.add(jitter(level, 0.08), jitter(level, 0.08), jitter(level, 0.08));
            Vec3 target = new Vec3(pos.getX() + 0.5 + jitter(level, 0.35), pos.getY() + 0.3, pos.getZ() + 0.5 + jitter(level, 0.35));
            int ticks = 8 + level.random.nextInt(8);
            Vec3 v = launch(start, target, ticks).add(jitter(level, 0.025), jitter(level, 0.025), jitter(level, 0.025));
            // count 0 makes the client take the three spreads as the particle's speed
            level.sendParticles(ModParticles.LAPIS_SPRINKLE.get(), start.x, start.y, start.z, 0, v.x, v.y, v.z, 1.0);
        }
        level.playSound(null, pos, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F);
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
        level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 30, 0.3, 0.3, 0.3, 0.5);
    }

    /**
     * Where the dust leaves the hand: a little in front of the eyes, low, to the side of the hand that holds it. Falls back to above
     * the cauldron when the player has left, changed dimension or walked off.
     */
    private static Vec3 handPosition(ServerLevel level, Pending p) {
        Player player = p.player == null ? null : level.getPlayerByUUID(p.player);
        Vec3 above = Vec3.atCenterOf(p.pos).add(0, 1.1, 0);
        if (player == null || player.distanceToSqr(above) > HAND_RANGE * HAND_RANGE) return above;
        Vec3 look = player.getViewVector(1.0F);
        Vec3 right = new Vec3(-look.z, 0, look.x);
        right = right.lengthSqr() < 1.0E-6 ? Vec3.ZERO : right.normalize();
        boolean rightHand = (p.hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT);
        return player.getEyePosition().add(look.scale(0.45)).add(right.scale(rightHand ? 0.3 : -0.3)).add(0, -0.35, 0);
    }

    /** The starting speed that carries a grain from start to target in the given ticks under {@link #SPRINKLE_GRAVITY}, no drag. */
    static Vec3 launch(Vec3 start, Vec3 target, int ticks) {
        Vec3 d = target.subtract(start);
        // a particle subtracts gravity before each move, so after n ticks it has fallen g * n(n+1)/2
        return new Vec3(d.x / ticks, d.y / ticks + SPRINKLE_GRAVITY * (ticks + 1) / 2.0, d.z / ticks);
    }

    private static double jitter(ServerLevel level, double spread) {
        return (level.random.nextDouble() * 2 - 1) * spread;
    }

    private static boolean convertible(BlockState state) {
        return state.is(Blocks.CAULDRON) || state.is(Blocks.WATER_CAULDRON);
    }

    private static boolean pending(ServerLevel level, BlockPos pos) {
        for (Pending p : PENDING) if (p.level == level && p.pos.equals(pos)) return true;
        return false;
    }

    /** A vanilla cauldron holds one bucket in three levels. */
    static int waterMl(int vanillaLevel) {
        return vanillaLevel >= 3 ? CauldronBlockEntity.BATCH_ML : vanillaLevel * CauldronBlockEntity.BATCH_ML / 3;
    }
}
