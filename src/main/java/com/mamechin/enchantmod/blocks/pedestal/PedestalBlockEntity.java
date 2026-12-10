package com.mamechin.enchantmod.blocks.pedestal;

import com.mamechin.enchantmod.blocks.BlockEntityHelper;
import com.mamechin.enchantmod.registry.ModTags;
import java.util.List;
import java.util.UUID;

import com.mamechin.enchantmod.registry.ModBlockEntities;
import com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity;
import com.mamechin.enchantmod.multiblock.AreaScan;
import com.mamechin.enchantmod.multiblock.altar.AltarCoreBlockEntity;
import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.balance.PedestalBalance;
import com.mamechin.enchantmod.items.cube.EnchantCube;
import com.mamechin.enchantmod.registry.ModDataComponents;
import com.mamechin.enchantmod.enchanting.CubeContents;
import com.mamechin.enchantmod.blocks.SyncedBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The pedestal holds the item to enchant and an enchant cube. Shift and a quill scans: the pedestal links the nearest formed altar
 * core in its {@code altar_search} area and enchants with that altar's tier and the bookshelves the altar linked (author,
 * 2026-12-06: the altar is the pedestal's frame; the spinning wheel is gone). A quill starts an enchanting ({@link PedestalSpin}; author,
 * 2026-11-23): the linked shelves must hold enough power for every fitting enchant at its highest level; books are picked, up to
 * {@code books_per_shelf} a shelf; the pedestal and the altar spin up; then one enchant at a time is rolled and charged, its power flowing
 * from the books at the tier's rate (a book gives only what is needed, keeps the rest as {@code spent_power}, and turns plain once
 * empty) and fixed onto the item when it is in; finally the spin slows down. The client draws the flow ({@code client/PedestalRibbons}).
 */
public class PedestalBlockEntity extends SyncedBlockEntity {
    public static final int ITEM = 0, CUBE = 1;

    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return (slot == CUBE) == (stack.getItem() instanceof EnchantCube) && !stack.is(ModTags.QUILLS);
        }

        @Override
        protected void onContentsChanged(int slot) {
            sync();
        }
    };

    /** The phase of the enchanting ({@link PedestalSpin}), ticks into it and its length. Synced; the client counts ticks on its own between syncs. */
    private int phase = PedestalSpin.IDLE, phaseTicks, phaseLength;
    private UUID starter;
    /** The altar core linked by the last scan, or null. Synced. */
    private BlockPos altar;
    /** Enchant power in the linked shelves, refreshed by the server once a second. Synced. */
    private int power;
    /** The enchanting in progress: books, enchants, feeds. Synced. */
    private final PedestalRun run = new PedestalRun(this);
    /** Started from the altar's queue: see {@link #chained()}. Synced. */
    private boolean chained;
    /** Client only: the spin's look. */
    private final PedestalVisuals visuals = new PedestalVisuals(this);

    public PedestalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PEDESTAL.get(), pos, state);
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public boolean busy() {
        return phase != PedestalSpin.IDLE;
    }

    public int phase() {
        return phase;
    }

    /** Length of the current phase in ticks. */
    public int phaseLength() {
        return phaseLength;
    }

    /** Ticks into the current phase, smoothed with the partial tick. */
    public float phaseTime(float partialTick) {
        return phaseTicks + partialTick;
    }

    /** Spin speed from 0 to 1. */
    public float speed(float partialTick) {
        return PedestalSpin.speed(phase, phaseTicks + partialTick, phaseLength);
    }

    /**
     * How strongly the pedestal's glow shows, 0 to 1 (author, 2026-12-06): with the spin, but a queued pedestal lights up without spinning
     * (fading in over the warm-up's length) and stays lit through its own warm-up once its turn comes.
     */
    public float glow(float partialTick) {
        if (phase == PedestalSpin.QUEUED) return phaseLength <= 0 ? 1 : Math.min(1, (phaseTicks + partialTick) / phaseLength);
        return chained && phase == PedestalSpin.WARMUP ? 1 : speed(partialTick);
    }

    /** The client-side look of the spin: angle, ribbon sources, glyph burst. */
    public PedestalVisuals visuals() {
        return visuals;
    }

    /** How many enchants are fixed so far: the charging enchant's number, so each enchant's ribbons take their own shape. */
    public int enchantIndex() {
        return run.fixedCount();
    }

    List<PedestalRun.Book> pickedBooks() {
        return run.books;
    }

    List<PedestalRun.Feed> feeds() {
        return run.feeds;
    }

    List<PedestalRun.Feed> trail() {
        return run.trail;
    }

    /** The linked altar's tier, or -1 without a formed linked altar. */
    public int tier() {
        AltarCoreBlockEntity s = linkedAltar();
        return s == null ? -1 : s.tier();
    }

    /** The altar core linked by the last scan, or null. */
    public BlockPos altar() {
        return altar;
    }

    /** The linked altar while it stands formed, else null. */
    public AltarCoreBlockEntity linkedAltar() {
        return altar != null && level != null && level.getBlockEntity(altar) instanceof AltarCoreBlockEntity s && s.formed() ? s : null;
    }

    /** The chiseled bookshelves the linked altar linked; none without one. */
    public List<BlockPos> shelves() {
        AltarCoreBlockEntity s = linkedAltar();
        return s == null ? List.of() : s.shelves();
    }

    public int power() {
        return power;
    }

    /**
     * Links the nearest formed altar core in the {@code altar_search} area (author, 2026-12-06: the pedestal finds the altar, placed freely
     * round it) and tells the altar, which then follows this pedestal's enchanting. Server side only.
     */
    public void scan(Player player) {
        if (busy()) {
            player.displayClientMessage(Component.translatable("message.enchantmod.pedestal.busy"), true);
            return;
        }
        altar = null;
        for (BlockEntity be : AreaScan.blockEntitiesIn(level, worldPosition, Balance.current().pedestal().altarSearch())) {
            if (be instanceof AltarCoreBlockEntity s && s.formed() && (altar == null || be.getBlockPos().distSqr(worldPosition) < altar.distSqr(worldPosition))) altar = be.getBlockPos();
        }
        AltarCoreBlockEntity linked = linkedAltar();
        if (linked != null) linked.claim(worldPosition); // follows this pedestal unless another one enchants with it now
        power = currentPower();
        sync();
        player.displayClientMessage(linked == null ? Component.translatable("message.enchantmod.pedestal.no_altar")
                : Component.translatable("message.enchantmod.pedestal.scanned", linked.tier(), shelves().size(), CreativeShelfBlockEntity.display(power)), true);
    }

    private int currentPower() {
        return BookPower.onShelves(level, shelves());
    }

    /**
     * Starts the enchanting when the linked shelves hold enough power for every fitting enchant at the highest level it can roll
     * (author, 2026-11-23: checked up front). Random enchanted books are picked, up to {@code books_per_shelf} from each shelf, the shelves
     * in a random order. When another pedestal is enchanting with the same altar (author, 2026-12-06), this one queues behind it instead and
     * starts when its turn comes ({@link AltarCoreBlockEntity#serverTick}); a quill on a queued pedestal leaves the queue. Server side only.
     */
    public void start(Player player) {
        AltarCoreBlockEntity s = linkedAltar();
        if (phase == PedestalSpin.QUEUED) {
            if (s != null) s.leaveQueue(worldPosition);
            enter(PedestalSpin.IDLE, 0);
            tell(player, Component.translatable("message.enchantmod.pedestal.queue_left"));
            return;
        }
        if (busy()) {
            tell(player, Component.translatable("message.enchantmod.pedestal.busy"));
            return;
        }
        if (!ready(player)) return;
        if (!s.claim(worldPosition)) {
            int ahead = s.enqueue(worldPosition);
            starter = player.getUUID();
            chained = false;
            enter(PedestalSpin.QUEUED, Balance.current().pedestal().rampUp()); // the length only times its glow fading in
            tell(player, Component.translatable("message.enchantmod.pedestal.queued", ahead));
            return;
        }
        begin(player.getUUID(), player, false);
    }

    /** Has an item, a cube and a linked altar; says what is missing otherwise. */
    private boolean ready(Player player) {
        ItemStack target = inventory.getStackInSlot(ITEM), cube = inventory.getStackInSlot(CUBE);
        if (target.isEmpty() || cube.isEmpty()) {
            tell(player, Component.translatable("message.enchantmod.pedestal.need_both"));
            return false;
        }
        if (tier() < 0) {
            tell(player, Component.translatable("message.enchantmod.pedestal.not_scanned"));
            return false;
        }
        return true;
    }

    /**
     * This queued pedestal's turn at the altar: it starts as if its quill had been used now (the power is checked now, after the pedestals
     * before it drew theirs). False when it cannot start; then it is idle again and its starter, if online, is told why.
     */
    public boolean beginFromQueue() {
        if (phase != PedestalSpin.QUEUED) return false;
        Player player = player();
        phase = PedestalSpin.IDLE;
        if (ready(player) && begin(starter, player, true)) return true;
        enter(PedestalSpin.IDLE, 0);
        return false;
    }

    /** Picks the books and spins up; {@code chained} when it took over an altar that was already spinning for the pedestal before it. */
    private boolean begin(UUID who, Player player, boolean chained) {
        ItemStack target = inventory.getStackInSlot(ITEM), cube = inventory.getStackInSlot(CUBE);
        CubeContents contents = cube.getOrDefault(ModDataComponents.CUBE_CONTENTS.get(), CubeContents.EMPTY);
        PedestalBalance.Transmutation transmutation = transmutation(target, cube, contents);
        if (transmutation != null) {
            if (!run.prepareTransmute(transmutation.result(), transmutation.power(), shelves(), player)) return false;
        } else {
            var fits = run.fitting(target, contents);
            if (fits.isEmpty()) {
                tell(player, Component.translatable("message.enchantmod.pedestal.nothing"));
                return false;
            }
            if (!run.prepare(fits, shelves(), player)) return false;
        }
        starter = who;
        this.chained = chained;
        enter(PedestalSpin.WARMUP, Balance.current().pedestal().rampUp());
        return true;
    }

    /**
     * The transmutation for this item and cube (author, 2026-12-09; {@code transmutations} in {@code pedestal.json}): the cube must be the
     * listed one and empty, and the result a known item. Null when there is none.
     */
    private static PedestalBalance.Transmutation transmutation(ItemStack target, ItemStack cube, CubeContents contents) {
        if (target.isEmpty() || !contents.entries().isEmpty()) return null;
        PedestalBalance.Transmutation t = Balance.current().pedestal().transmutations().get(BuiltInRegistries.ITEM.getKey(target.getItem()).toString());
        if (t == null || !BuiltInRegistries.ITEM.getKey(cube.getItem()).toString().equals(t.cube())) return null;
        ResourceLocation result = ResourceLocation.tryParse(t.result());
        return result != null && BuiltInRegistries.ITEM.containsKey(result) ? t : null;
    }

    /** True when this pedestal took over a spinning altar from the queue: the altar then stays at full speed through this pedestal's warm-up. */
    public boolean chained() {
        return chained;
    }

    void enter(int newPhase, int length) {
        phase = newPhase;
        phaseTicks = 0;
        phaseLength = length;
        sync();
    }

    public void serverTick() {
        if (level.getGameTime() % 20 == 0 && !busy()) {
            int now = currentPower();
            if (now != power) {
                power = now;
                sync();
            }
        }
        if (!busy()) return;
        if (phase == PedestalSpin.QUEUED) {
            // the altar starts it; it only leaves on its own when the altar is gone or no longer has it in line
            AltarCoreBlockEntity s = linkedAltar();
            if (level.getGameTime() % 20 == 0 && (s == null || !s.queued(worldPosition))) {
                enter(PedestalSpin.IDLE, 0);
                tell(player(), Component.translatable("message.enchantmod.pedestal.queue_lost"));
            }
            return;
        }
        phaseTicks++;
        // the last ribbon is in the altar: the cube shatters (the client draws its threads), so it leaves the pedestal now
        if (phase == PedestalSpin.FINALE && phaseTicks == TRAIL_TICKS) {
            inventory.setStackInSlot(CUBE, ItemStack.EMPTY);
            level.playSound(null, worldPosition, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
        }
        if (phaseTicks < phaseLength) {
            setChanged();
            return;
        }
        switch (phase) {
            case PedestalSpin.WARMUP -> run.advance(false);
            case PedestalSpin.CHARGE -> run.advance(true);
            case PedestalSpin.FINALE -> run.finish();
            default -> {
                phase = PedestalSpin.IDLE;
                run.clearFeeds();
                power = currentPower();
                sync();
            }
        }
    }

    Player player() {
        return starter == null ? null : level.getPlayerByUUID(starter);
    }

    /** Ticks for a charged enchant's ribbon tail to be pulled into the altar; the finale starts with the last one. */
    public static final int TRAIL_TICKS = 40;

    /** Block event: the threads merged into the item and the enchants are fixed; the client bursts enchant glyphs out of the item. */
    private static final int FIXED_EVENT = 1;

    /** Tells the clients the enchants are fixed (they burst glyphs out of the item). */
    void fixedEvent() {
        level.blockEvent(worldPosition, getBlockState().getBlock(), FIXED_EVENT, 0);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != FIXED_EVENT) return super.triggerEvent(id, param);
        if (level != null && level.isClientSide) visuals.burstSoon();
        return true;
    }

    public void clientTick() {
        visuals.tick();
        if (!busy()) return;
        if (phaseTicks < phaseLength) phaseTicks++;
    }

    public void dropContents(Level level, BlockPos pos) {
        BlockEntityHelper.drop(level, pos, inventory);
    }

    static void tell(Player player, Component message) {
        if (player != null) player.displayClientMessage(message, true);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", inventory.serializeNBT(registries));
        tag.putInt("phase", phase);
        tag.putInt("phase_ticks", phaseTicks);
        tag.putInt("phase_length", phaseLength);
        if (starter != null) tag.putUUID("starter", starter);
        tag.putInt("power", power);
        if (altar != null) tag.putLong("altar", altar.asLong());
        run.save(tag);
        tag.putBoolean("chained", chained);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("items"));
        phase = tag.getInt("phase");
        phaseTicks = tag.getInt("phase_ticks");
        phaseLength = tag.getInt("phase_length");
        starter = tag.hasUUID("starter") ? tag.getUUID("starter") : null;
        power = tag.getInt("power");
        altar = tag.contains("altar") ? BlockPos.of(tag.getLong("altar")) : null;
        run.load(tag);
        chained = tag.getBoolean("chained");
    }
}
