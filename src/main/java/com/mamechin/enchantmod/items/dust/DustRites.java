package com.mamechin.enchantmod.items.dust;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import com.mamechin.enchantmod.blocks.cauldron.CauldronUpgrade;
import com.mamechin.enchantmod.blocks.press.PrintingPressUpgrade;
import com.mamechin.enchantmod.blocks.scribing.ScribingTableUpgrade;
import com.mamechin.enchantmod.blocks.workbench.WorkbenchUpgrade;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Runs the lapis dust rites ({@link DustRite}). Used on a block a rite accepts, one dust is spent and a burst of grains flies in an
 * arc from the hand of the player who used it (from above if that player is gone) onto the rite's landing area (author,
 * 2026-12-08: a burst, not a stream). Once the dust has settled the enchant sound and particles play and the blocks change. A rite
 * still waiting when the server stops is lost, and so is its dust.
 */
public final class DustRites {
    private DustRites() {}

    /** Every rite, tried in order; the first that gives a plan wins. */
    private static final List<DustRite> RITES = List.<DustRite>of(CauldronUpgrade::plan, WorkbenchUpgrade::plan, PrintingPressUpgrade::plan, ScribingTableUpgrade::plan);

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
        final DustRite.Plan plan;
        final UUID player; // null when no player used it
        final InteractionHand hand;
        int age;

        Pending(ServerLevel level, DustRite.Plan plan, UUID player, InteractionHand hand) {
            this.level = level;
            this.plan = plan;
            this.player = player;
            this.hand = hand;
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DustRites::onUse);
        NeoForge.EVENT_BUS.addListener(DustRites::onTick);
    }

    private static void onUse(UseItemOnBlockEvent event) {
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.ITEM_BEFORE_BLOCK) return;
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModItems.LAPIS_DUST.get())) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        Player player = event.getPlayer();
        DustRite.Plan plan = null;
        for (DustRite rite : RITES) {
            plan = rite.plan(level, pos, level.getBlockState(pos), player);
            if (plan != null) break;
        }
        if (plan == null) return;

        if (level instanceof ServerLevel server) {
            if (pending(server, pos)) {
                event.cancelWithResult(ItemInteractionResult.CONSUME); // already dusted: keep the dust
                return;
            }
            PENDING.add(new Pending(server, plan, player == null ? null : player.getUUID(), event.getHand()));
            if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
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
            boolean loaded = p.plan.cells().stream().allMatch(level::isLoaded);
            if (!loaded || !p.plan.stillThere().test(level)) { // broken or changed meanwhile
                it.remove();
                continue;
            }
            if (p.age == 1) burst(level, p);
            if (p.age >= TRANSFORM_TICKS) {
                p.plan.apply().accept(level);
                AABB cells = cellBox(p.plan);
                Vec3 c = cells.getCenter();
                level.playSound(null, BlockPos.containing(c), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.ENCHANT, c.x, c.y, c.z, 30 * p.plan.cells().size(),
                        cells.getXsize() / 2, cells.getYsize() / 2, cells.getZsize() / 2, 0.5);
                it.remove();
            }
        }
    }

    /**
     * A handful of grains thrown at once from the hand onto the landing areas, shared evenly. Each is aimed at a random point of its
     * area, then nudged so the cloud spreads out; a few land just outside.
     */
    private static void burst(ServerLevel level, Pending p) {
        List<AABB> landings = p.plan.landings();
        Vec3 from = handPosition(level, p);
        for (int i = 0; i < BURST_GRAINS * p.plan.cells().size(); i++) {
            AABB land = landings.get(i % landings.size());
            Vec3 start = from.add(jitter(level, 0.08), jitter(level, 0.08), jitter(level, 0.08));
            Vec3 target = new Vec3(land.minX + level.random.nextDouble() * land.getXsize(), land.minY + level.random.nextDouble() * land.getYsize(),
                    land.minZ + level.random.nextDouble() * land.getZsize());
            int ticks = 8 + level.random.nextInt(8);
            Vec3 v = launch(start, target, ticks).add(jitter(level, 0.025), jitter(level, 0.025), jitter(level, 0.025));
            // count 0 makes the client take the three spreads as the particle's speed
            level.sendParticles(ModParticles.LAPIS_SPRINKLE.get(), start.x, start.y, start.z, 0, v.x, v.y, v.z, 1.0);
        }
        Vec3 c = cellBox(p.plan).getCenter();
        level.playSound(null, BlockPos.containing(c), SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F);
    }

    /**
     * Where the dust leaves the hand: a little in front of the eyes, low, to the side of the hand that holds it. Falls back to above
     * the blocks when the player has left, changed dimension or walked off.
     */
    private static Vec3 handPosition(ServerLevel level, Pending p) {
        Player player = p.player == null ? null : level.getPlayerByUUID(p.player);
        AABB cells = cellBox(p.plan);
        Vec3 above = new Vec3(cells.getCenter().x, cells.maxY + 0.8, cells.getCenter().z);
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

    /** The box round every block the rite changes. */
    private static AABB cellBox(DustRite.Plan plan) {
        AABB box = new AABB(plan.cells().get(0));
        for (BlockPos cell : plan.cells()) box = box.minmax(new AABB(cell));
        return box;
    }

    private static double jitter(ServerLevel level, double spread) {
        return (level.random.nextDouble() * 2 - 1) * spread;
    }

    private static boolean pending(ServerLevel level, BlockPos pos) {
        for (Pending p : PENDING) if (p.level == level && p.plan.cells().contains(pos)) return true;
        return false;
    }
}
