package com.mamechin.enchantmod.multiblock.altar;

import com.mamechin.enchantmod.blocks.pedestal.BookPower;
import com.mamechin.enchantmod.blocks.pedestal.PedestalBlockEntity;
import com.mamechin.enchantmod.blocks.pedestal.PedestalSpin;
import com.mamechin.enchantmod.registry.ModBlockEntities;
import com.mamechin.enchantmod.multiblock.GuidedCoreBlockEntity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity;
import com.mamechin.enchantmod.multiblock.AreaScan;

import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.balance.YggdrasilBalance;
import com.mamechin.enchantmod.registry.ModDataComponents;
import com.mamechin.enchantmod.items.yggdrasil.Refill;
import com.mamechin.enchantmod.items.yggdrasil.TreeData;
import com.mamechin.enchantmod.items.yggdrasil.Xp;
import com.mamechin.enchantmod.items.yggdrasil.YggdrasilItem;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Holds the build guide and the pedestal link ({@link GuidedCoreBlockEntity}), the bookshelves its scan linked (author, 2026-12-06: the
 * altar links the shelves and the pedestal links the altar) with their enchant power, and on the client the formed altar's animation clock: it
 * always runs (Fable's design, author 2026-11-22), at {@link #IDLE_PACE} at rest (author, 2026-11-22: half speed) and up to
 * {@link #MAX_PACE} with the linked pedestal's spin. Ticks are accumulated, not multiplied, so the motion does not jump when the pace changes.
 * It also holds a bound Yggdrasil ({@link YggdrasilItem}, one slot, opened from the formed altar): on the server it grows while its
 * owner is online, and every few seconds (by stage) it looks through the altar's shelves in a random order and refills the first
 * book it can ({@link Refill}: an enchanted book under its cap gets one enchant raised, a plain book gets a first enchant), paid from
 * the owner's XP. While the pedestal enchants it refills {@link #ENCHANTING_FACTOR} times as often, at that many times the XP.
 */
public class AltarCoreBlockEntity extends GuidedCoreBlockEntity implements MenuProvider {
    public static final float IDLE_PACE = 0.5F, MAX_PACE = 4;
    /** While the linked pedestal enchants, refills come this many times as often and each costs this many times the XP (author, 2026-12-04). */
    private static final int ENCHANTING_FACTOR = 2;
    /** Client only: animation time in ticks. */
    private float clock;
    /** The chiseled bookshelves linked by the last scan. */
    private List<BlockPos> shelves = List.of();
    /** Enchant power in the linked shelves, refreshed by the server once a second. Synced. */
    private int power;
    private final ItemStackHandler tree = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof YggdrasilItem && stack.has(ModDataComponents.TREE) && stack.get(ModDataComponents.TREE).bound();
        }

        @Override
        protected void onContentsChanged(int slot) {
            sync(); // clients draw the tree in the altar
        }
    };

    public AltarCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ALTAR_CORE.get(), pos, state);
    }

    /** 0 to 2, from the core block. */
    public int tier() {
        return getBlockState().getBlock() instanceof AltarCoreBlock core ? core.tier() : 0;
    }

    public boolean formed() {
        return getBlockState().getBlock() instanceof AltarCoreBlock && getBlockState().getValue(AltarCoreBlock.FORMED);
    }

    /** The chiseled bookshelves linked by the last scan. */
    public List<BlockPos> shelves() {
        return shelves;
    }

    public int power() {
        return power;
    }

    /** Links every chiseled bookshelf in the tier's area ({@code altar/altar.json}). Server side only. */
    public void scan(Player player) {
        PedestalBlockEntity pedestal = linkedPedestal();
        if (pedestal != null && pedestal.busy()) {
            player.displayClientMessage(Component.translatable("message.enchantmod.pedestal.busy"), true);
            return;
        }
        shelves = AreaScan.blockEntitiesIn(level, worldPosition, AltarTiers.tier(tier()).scan()).stream()
                .filter(be -> be instanceof ChiseledBookShelfBlockEntity || be instanceof CreativeShelfBlockEntity).map(be -> be.getBlockPos()).toList();
        power = currentPower();
        sync();
        player.displayClientMessage(Component.translatable("message.enchantmod.altar.scanned", tier(), shelves.size(), CreativeShelfBlockEntity.display(power)), true);
    }

    private int currentPower() {
        return BookPower.onShelves(level, shelves);
    }

    /** The linked pedestal if it still links this altar back, else null. */
    public PedestalBlockEntity linkedPedestal() {
        return pedestal() != null && level != null && level.getBlockEntity(pedestal()) instanceof PedestalBlockEntity a && worldPosition.equals(a.altar()) ? a : null;
    }

    /**
     * Animation speed: {@link #IDLE_PACE} at rest, up to {@link #MAX_PACE} at the pedestal's full spin; full through the warm-up of a pedestal that
     * took over from the queue, so the altar does not slow down between queued enchantings (author, 2026-12-06).
     */
    public float pace(float partialTick) {
        return IDLE_PACE + (MAX_PACE - IDLE_PACE) * glow(partialTick);
    }

    /** How far the linked pedestal's spin carries the altar, 0 at rest to 1 enchanting: its pace and how strongly its glow shows. */
    public float glow(float partialTick) {
        PedestalBlockEntity pedestal = linkedPedestal();
        return pedestal == null ? 0 : pedestal.chained() && pedestal.phase() == PedestalSpin.WARMUP ? 1 : pedestal.speed(partialTick);
    }

    /** Pedestals waiting to enchant with this altar, first in line first (author, 2026-12-06). Server side, saved. */
    private final List<BlockPos> waiting = new ArrayList<>();

    /**
     * True while {@code pedestal} spins up or charges: the altar is taken. Once its last enchant is charged it needs nothing more from the
     * altar, so its finale and cool-down already free it for the next pedestal in line (author, 2026-12-06).
     */
    private static boolean enchanting(PedestalBlockEntity pedestal) {
        int p = pedestal.phase();
        return p == PedestalSpin.WARMUP || p == PedestalSpin.CHARGE;
    }

    /**
     * The pedestal at {@code pos} wants this altar: it gets it (the altar follows it) unless another pedestal is enchanting with it now or
     * pedestals are already waiting; then false, and the caller should {@link #enqueue}.
     */
    public boolean claim(BlockPos pos) {
        PedestalBlockEntity current = linkedPedestal();
        if (current != null && !current.getBlockPos().equals(pos) && enchanting(current)) return false;
        if (!waiting.isEmpty() && !waiting.get(0).equals(pos)) return false;
        waiting.remove(pos);
        setPedestal(pos);
        return true;
    }

    /** Puts the pedestal at {@code pos} in line; how many enchantings are ahead of it (the running one included). */
    public int enqueue(BlockPos pos) {
        if (!waiting.contains(pos)) waiting.add(pos);
        setChanged();
        PedestalBlockEntity current = linkedPedestal();
        return waiting.indexOf(pos) + (current != null && enchanting(current) ? 1 : 0);
    }

    public void leaveQueue(BlockPos pos) {
        if (waiting.remove(pos)) setChanged();
    }

    public boolean queued(BlockPos pos) {
        return waiting.contains(pos);
    }

    /** Once the enchanting pedestal has charged its last enchant (finale, cool-down or gone), the next waiting pedestal that can start takes the altar over. */
    private void nextInLine() {
        PedestalBlockEntity current = linkedPedestal();
        if (waiting.isEmpty() || (current != null && enchanting(current))) return;
        while (!waiting.isEmpty()) {
            BlockPos pos = waiting.remove(0);
            setChanged();
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof PedestalBlockEntity pedestal) || pedestal.phase() != PedestalSpin.QUEUED || !worldPosition.equals(pedestal.altar())) continue;
            setPedestal(pos);
            if (pedestal.beginFromQueue()) return;
        }
    }

    /** Animation time in seconds, smoothed with the partial tick. */
    public float seconds(float partialTick) {
        return (clock + pace(partialTick) * partialTick) / 20;
    }

    public void clientTick() {
        clock += pace(0);
    }

    public ItemStackHandler tree() {
        return tree;
    }

    /**
     * Server side, while formed: refreshes the shelves' power once a second, grows the tree and refills a book on its stage's schedule.
     * The tree does nothing while its owner is offline.
     */
    public void serverTick() {
        nextInLine();
        if (level.getGameTime() % 20 == 0) {
            // the stand stays plain blocks, so nothing tells the core when one is broken: it looks once a second
            if (!AltarTiers.standIntact(level, worldPosition, tier())) {
                AltarCoreBlock.unform(level, worldPosition);
                return;
            }
            int now = currentPower();
            if (now != power) {
                power = now;
                sync();
            }
        }
        ItemStack stack = tree.getStackInSlot(0);
        TreeData data = stack.get(ModDataComponents.TREE);
        if (data == null || level == null || level.getServer() == null) return;
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(data.owner());
        if (owner == null) return;
        long time = level.getGameTime();
        if (time % YggdrasilItem.GROWTH_STEP == 0) {
            int before = YggdrasilItem.stageIndex(stack);
            YggdrasilItem.grow(stack, owner, YggdrasilItem.GROWTH_STEP);
            if (YggdrasilItem.stageIndex(stack) != before) sync(); // a new stage changes the tree clients draw
            else setChanged();
        }
        YggdrasilBalance.Stage stage = YggdrasilItem.stage(stack);
        long interval = stage.checkSeconds() * 20L;
        if (time % (interval / ENCHANTING_FACTOR) != 0) return;
        PedestalBlockEntity pedestal = linkedPedestal();
        if (pedestal != null && pedestal.busy()) refill(owner, stage.xpPerPower() * ENCHANTING_FACTOR);
        else if (time % interval == 0) refill(owner, stage.xpPerPower());
    }

    /**
     * Adds one level to the first book that can take one its owner can pay for: {@code xpPerPower} times the enchant's rarity weight, the
     * power the level adds (author, 2026-12-04: rarer enchants cost more to refill).
     */
    private void refill(ServerPlayer owner, int xpPerPower) {
        int xp = Xp.total(owner.experienceLevel, owner.experienceProgress);
        if (xp < xpPerPower) return;
        List<BlockPos> order = new ArrayList<>(shelves);
        Util.shuffle(order, level.random);
        for (BlockPos pos : order) {
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof ChiseledBookShelfBlockEntity shelf)) continue;
            List<Integer> slots = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
            Util.shuffle(slots, level.random);
            for (int slot : slots) {
                ItemStack book = shelf.getItem(slot);
                Holder<Enchantment> pick = Refill.pick(book, level.registryAccess(), level.random);
                if (pick == null) continue;
                int cost = xpPerPower * Balance.current().pedestal().weight(pick.unwrapKey().map(k -> k.location().toString()).orElse(""));
                if (xp < cost) continue;
                ItemStack refilled = Refill.addLevel(book, pick);
                if (refilled != book) shelf.setItem(slot, refilled); // an empty book becomes an enchanted one
                shelf.setChanged();
                owner.giveExperiencePoints(-cost);
                strike(shelf, slot);
                return;
            }
        }
    }

    /**
     * The refill's lightning from the altar's centre to the book's slot on the shelf front (author, 2026-11-23), drawn by each nearby
     * client ({@link LightningPayload}), with an amethyst chime and a quiet crackle at the shelf.
     */
    private void strike(ChiseledBookShelfBlockEntity shelf, int slot) {
        BlockPos pos = shelf.getBlockPos();
        Vec3 target = com.mamechin.enchantmod.blocks.pedestal.ShelfSlot.front(pos, shelf.getBlockState(), slot);
        LightningPayload bolt = new LightningPayload(Vec3.atCenterOf(worldPosition), target, level.random.nextLong());
        PacketDistributor.sendToPlayersTrackingChunk((ServerLevel) level, new ChunkPos(worldPosition), bolt);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1, 1);
        level.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.3F, 1.8F);
    }

    /** Drops the tree at the core (the altar was broken or released). */
    public void dropTree() {
        ItemStack stack = tree.getStackInSlot(0);
        if (stack.isEmpty() || level == null) return;
        Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack.copy());
        tree.setStackInSlot(0, ItemStack.EMPTY);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.enchantmod.altar");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new AltarMenu(id, playerInventory, tree, ContainerLevelAccess.create(level, worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tree", tree.serializeNBT(registries));
        tag.putLongArray("shelves", shelves.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("power", power);
        tag.putLongArray("waiting", waiting.stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("tree")) tree.deserializeNBT(registries, tag.getCompound("tree"));
        shelves = Arrays.stream(tag.getLongArray("shelves")).mapToObj(BlockPos::of).toList();
        power = tag.getInt("power");
        waiting.clear();
        Arrays.stream(tag.getLongArray("waiting")).mapToObj(BlockPos::of).forEach(waiting::add);
    }
}
