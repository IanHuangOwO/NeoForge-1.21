package com.mamechin.enchantmod.blocks.pedestal;

import com.mamechin.enchantmod.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mamechin.enchantmod.registry.ModBlockEntities;
import com.mamechin.enchantmod.items.books.Books;
import com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity;
import com.mamechin.enchantmod.multiblock.AreaScan;
import com.mamechin.enchantmod.multiblock.altar.AltarCoreBlockEntity;
import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.registry.ModParticles;
import com.mamechin.enchantmod.items.cube.EnchantCube;
import com.mamechin.enchantmod.registry.ModDataComponents;
import com.mamechin.enchantmod.enchanting.CubeContents;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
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
public class PedestalBlockEntity extends BlockEntity {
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
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    };

    /** The phase of the enchanting ({@link PedestalSpin}), ticks into it and its length. Synced; the client counts ticks on its own between syncs. */
    private int phase = PedestalSpin.IDLE, phaseTicks, phaseLength;
    private UUID starter;
    /** Client only: how far the flyer has turned, in degrees. */
    private float angle;
    /** The altar core linked by the last scan, or null. Synced. */
    private BlockPos altar;
    /** Enchant power in the linked shelves, refreshed by the server once a second. Synced. */
    private int power;
    /** The books picked to pay for the enchanting in progress, in the order they are drawn from. Synced (the client draws ribbons from them). */
    private final List<Book> books = new ArrayList<>();
    /** The cube's enchants still to charge, in order, as enchantment ids. */
    private final List<String> queue = new ArrayList<>();
    /** The enchant charging now (id and rolled level), and how much each book gives to it. Synced. */
    private String current = "";
    private int currentLevel;
    private final List<Feed> feeds = new ArrayList<>();
    /** The feeds of the enchant fixed last: its ribbons' tails are still being drawn in early in the next phase (synced). */
    private final List<Feed> trail = new ArrayList<>();
    /** Client: ticks until the glyph burst of the enchant just fixed, once its power has visibly reached the item; -1 for none. */
    private int burstIn = -1;
    /** Enchants fixed so far (id and level), and rolls that gave nothing. */
    private final List<String> fixed = new ArrayList<>();
    private int failed;
    /** Why the enchanting stopped early (a lang key), said at the end of the finale instead of the result; empty when it ran through. */
    private String stopReason = "";
    /** Started from the altar's queue: see {@link #chained()}. Synced. */
    private boolean chained;

    /** A picked book: its shelf and slot. */
    public record Book(BlockPos shelf, int slot) {}

    /** What book {@code book} (an index into {@link #books}) gives to the enchant charging now. */
    public record Feed(int book, int amount) {}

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

    /** How far the charging enchant is, 0 to 1, smoothed with the partial tick; 0 outside the charge. */
    public float chargeProgress(float partialTick) {
        return phase == PedestalSpin.CHARGE && phaseLength > 0 ? Math.min(1, (phaseTicks + partialTick) / phaseLength) : 0;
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

    /** Where the books feeding the enchant charging now are: the front of each book's slot. Client side, for the ribbons. */
    public List<Vec3> feedSources() {
        return sources(feeds);
    }

    /** Where the books of the enchant fixed last are, for its ribbons' tails. Client side. */
    public List<Vec3> trailSources() {
        return sources(trail);
    }

    /** How many enchants are fixed so far: the charging enchant's number, so each enchant's ribbons take their own shape. */
    public int enchantIndex() {
        return fixed.size();
    }

    /** The most ribbons drawn for one enchant; a high level drains hundreds of books, too many to draw each frame. */
    private static final int MAX_RIBBONS = 24;

    /** The book fronts of {@code list}, or of {@link #MAX_RIBBONS} feeds spread evenly over it when it is longer. */
    private List<Vec3> sources(List<Feed> list) {
        List<Vec3> out = new ArrayList<>();
        int shown = Math.min(list.size(), MAX_RIBBONS);
        for (int i = 0; i < shown; i++) {
            Feed f = list.get(i * list.size() / shown);
            if (f.book() < 0 || f.book() >= books.size()) continue;
            Book b = books.get(f.book());
            out.add(ShelfSlot.front(b.shelf(), level.getBlockState(b.shelf()), b.slot()));
        }
        return out;
    }

    /** Degrees turned so far, smoothed with the partial tick. Client side. */
    public float angle(float partialTick) {
        return angle + speed(partialTick) * MAX_DEGREES_PER_TICK * partialTick;
    }

    private static final float MAX_DEGREES_PER_TICK = 24;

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

    /** A book's enchant power less what a pedestal has already drawn from it. */
    public static int remainingPower(ItemStack stack) {
        return Math.max(0, bookPower(stack) - stack.getOrDefault(ModDataComponents.SPENT_POWER.get(), 0));
    }

    /** Enchant power of a book: the sum over its stored enchants of level times the enchantment's weight ({@code pedestal.json}). */
    private static int bookPower(ItemStack stack) {
        ItemEnchantments stored = stack.get(DataComponents.STORED_ENCHANTMENTS);
        if (stored == null) return 0;
        Balance.Pedestal table = Balance.current().pedestal();
        int sum = 0;
        for (var e : stored.entrySet()) {
            String id = e.getKey().unwrapKey().map(k -> k.location().toString()).orElse("");
            sum += e.getIntValue() * table.weight(id);
        }
        return sum;
    }

    private int currentPower() {
        return shelfPower(level, shelves());
    }

    /** Enchant power left in the books on {@code shelves}; {@link CreativeShelfBlockEntity#INFINITE} when a creative bookshelf is among them. */
    public static int shelfPower(Level level, List<BlockPos> shelves) {
        long sum = 0;
        for (BlockPos pos : shelves) {
            if (!level.isLoaded(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof CreativeShelfBlockEntity) return CreativeShelfBlockEntity.INFINITE;
            if (!(be instanceof ChiseledBookShelfBlockEntity shelf)) continue;
            for (int slot = 0; slot < shelf.getContainerSize(); slot++) sum += remainingPower(shelf.getItem(slot));
        }
        return (int) Math.min(sum, CreativeShelfBlockEntity.INFINITE - 1);
    }

    /** What a picked book has left to give: endless on a creative bookshelf. */
    private int remaining(Book b) {
        return level.getBlockEntity(b.shelf()) instanceof CreativeShelfBlockEntity ? CreativeShelfBlockEntity.INFINITE : remainingPower(bookAt(b));
    }

    /** The cube's enchants the item can take now (it supports them and they do not clash with what it has), with their holders. */
    private List<Map.Entry<CubeContents.Entry, Holder<Enchantment>>> fitting(ItemStack target, CubeContents contents) {
        var registry = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var have = EnchantmentHelper.getEnchantmentsForCrafting(target).keySet();
        List<Map.Entry<CubeContents.Entry, Holder<Enchantment>>> out = new ArrayList<>();
        for (CubeContents.Entry entry : contents.entries()) {
            Holder<Enchantment> holder = registry.get(ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(entry.enchantment()))).orElse(null);
            if (holder != null && holder.value().canEnchant(target) && EnchantmentHelper.isEnchantmentCompatible(have, holder)) out.add(Map.entry(entry, holder));
        }
        return out;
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
    private boolean begin(java.util.UUID who, Player player, boolean chained) {
        ItemStack target = inventory.getStackInSlot(ITEM), cube = inventory.getStackInSlot(CUBE);
        var fits = fitting(target, cube.getOrDefault(ModDataComponents.CUBE_CONTENTS.get(), CubeContents.EMPTY));
        if (fits.isEmpty()) {
            tell(player, Component.translatable("message.enchantmod.pedestal.nothing"));
            return false;
        }
        int cost = fits.stream().mapToInt(e -> Balance.current().pedestal().cost(e.getKey().enchantment(), e.getKey().chances().stream().mapToInt(CubeContents.Chance::level).max().orElse(0))).sum();
        List<BlockPos> order = new ArrayList<>(shelves());
        Util.shuffle(order, level.random);
        List<Book> picked = new ArrayList<>();
        long available = 0;
        for (BlockPos pos : order) {
            if (level.getBlockEntity(pos) instanceof CreativeShelfBlockEntity) {
                // a creative bookshelf gives as many endless books as a shelf may give, one per slot for the ribbons
                for (int slot = 0; slot < Math.min(6, Balance.current().pedestal().booksPerShelf()); slot++) picked.add(new Book(pos, slot));
                available = CreativeShelfBlockEntity.INFINITE;
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof ChiseledBookShelfBlockEntity shelf)) continue;
            List<Integer> slots = new ArrayList<>();
            for (int slot = 0; slot < shelf.getContainerSize(); slot++) if (remainingPower(shelf.getItem(slot)) > 0) slots.add(slot);
            Util.shuffle(slots, level.random);
            for (int slot : slots.subList(0, Math.min(slots.size(), Balance.current().pedestal().booksPerShelf()))) {
                picked.add(new Book(pos, slot));
                available += remainingPower(shelf.getItem(slot));
            }
        }
        if (available < cost) {
            tell(player, Component.translatable("message.enchantmod.pedestal.not_enough", (int) available, cost));
            return false;
        }
        books.clear();
        books.addAll(picked);
        queue.clear();
        fits.forEach(e -> queue.add(e.getKey().enchantment()));
        feeds.clear();
        trail.clear();
        fixed.clear();
        failed = 0;
        current = "";
        starter = who;
        this.chained = chained;
        enter(PedestalSpin.WARMUP, Balance.current().pedestal().rampUp());
        tell(player, Component.translatable("message.enchantmod.pedestal.started", cost, picked.size()));
        return true;
    }

    /** True when this pedestal took over a spinning altar from the queue: the altar then stays at full speed through this pedestal's warm-up. */
    public boolean chained() {
        return chained;
    }

    private void enter(int newPhase, int length) {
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
            case PedestalSpin.WARMUP -> nextEnchant();
            case PedestalSpin.CHARGE -> {
                if (fixCurrent()) nextEnchant();
            }
            case PedestalSpin.FINALE -> finish();
            default -> {
                phase = PedestalSpin.IDLE;
                feeds.clear();
                power = currentPower();
                sync();
            }
        }
    }

    private Player player() {
        return starter == null ? null : level.getPlayerByUUID(starter);
    }

    /**
     * Rolls the next enchant in the queue and starts charging it: its cost at the rolled level ({@link Balance.Pedestal#cost}), drawn from the picked
     * books in order, each giving only what is still needed ({@link PedestalPower#allot}). An enchant that rolls nothing, or that clashes
     * with one charged just now, is skipped. When the queue is empty the enchanting ends.
     */
    private void nextEnchant() {
        ItemStack target = inventory.getStackInSlot(ITEM), cube = inventory.getStackInSlot(CUBE);
        CubeContents contents = cube.getOrDefault(ModDataComponents.CUBE_CONTENTS.get(), CubeContents.EMPTY);
        while (!queue.isEmpty()) {
            String id = queue.remove(0);
            Holder<Enchantment> holder = enchantment(id);
            CubeContents.Entry entry = contents.entries().stream().filter(e -> e.enchantment().equals(id)).findFirst().orElse(null);
            if (holder == null || entry == null || target.isEmpty() || !EnchantmentHelper.isEnchantmentCompatible(haveAndCharged(target), holder)) continue;
            int rolled = entry.roll(level.random.nextDouble());
            if (rolled <= 0) {
                failed++;
                continue;
            }
            int cost = Balance.current().pedestal().cost(id, rolled);
            int[] remaining = new int[books.size()];
            for (int i = 0; i < books.size(); i++) remaining[i] = remaining(books.get(i));
            int[] taken = PedestalPower.allot(remaining, cost);
            if (taken == null) {
                stop("message.enchantmod.pedestal.lost_book");
                return;
            }
            feeds.clear();
            for (int i = 0; i < taken.length; i++) if (taken[i] > 0) feeds.add(new Feed(i, taken[i]));
            current = id;
            currentLevel = rolled;
            enter(PedestalSpin.CHARGE, PedestalSpin.chargeTicks(feeds.size(), Balance.current().pedestal().drainTicksPerBook(), Balance.current().pedestal().maxChargeTicks()));
            return;
        }
        stop(null);
    }

    /** The item's enchantments and those charged so far, which are only fixed onto it at the end of the finale. */
    private java.util.Set<Holder<Enchantment>> haveAndCharged(ItemStack target) {
        java.util.Set<Holder<Enchantment>> have = new java.util.HashSet<>(EnchantmentHelper.getEnchantmentsForCrafting(target).keySet());
        for (String f : fixed) {
            Holder<Enchantment> h = enchantment(f.split("\\|")[0]);
            if (h != null) have.add(h);
        }
        return have;
    }

    /**
     * The charged enchant's power is in the altar: the books give their share and the enchant waits for the finale (author, 2026-12-06:
     * it was fixed onto the item at once). False when a book went missing.
     */
    private boolean fixCurrent() {
        trail.clear();
        for (Feed f : feeds) {
            if (remaining(books.get(f.book())) < f.amount()) {
                stop("message.enchantmod.pedestal.lost_book");
                return false;
            }
        }
        for (Feed f : feeds) spend(books.get(f.book()), f.amount());
        trail.addAll(feeds);
        feeds.clear();
        if (enchantment(current) != null) {
            fixed.add(current + "|" + currentLevel);
            level.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return true;
    }

    /** End of the finale: the threads have merged into the item, so every charged enchant is fixed onto it, then the spin slows down. */
    private void finish() {
        ItemStack target = inventory.getStackInSlot(ITEM);
        List<Component> names = new ArrayList<>();
        for (String f : fixed) {
            String[] parts = f.split("\\|");
            Holder<Enchantment> holder = enchantment(parts[0]);
            if (holder == null || target.isEmpty()) continue;
            int lvl = Integer.parseInt(parts[1]);
            EnchantmentHelper.updateEnchantments(target, enchants -> enchants.upgrade(holder, lvl));
            names.add(Enchantment.getFullname(holder, lvl));
        }
        if (!target.isEmpty()) inventory.setStackInSlot(ITEM, target); // updateEnchantments changed the stack in place; this resyncs the client
        level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 1.2F);
        level.blockEvent(worldPosition, getBlockState().getBlock(), FIXED_EVENT, 0);
        tell(player(), !stopReason.isEmpty() ? Component.translatable(stopReason)
                : Component.translatable("message.enchantmod.pedestal.done", ComponentUtils.formatList(names, Component.literal(", "))));
        stopReason = "";
        enter(PedestalSpin.COOLDOWN, Balance.current().pedestal().rampDown());
    }

    /** Draws {@code amount} power from a book: it remembers what was spent, and turns into a plain book of its tier once empty. */
    private void spend(Book b, int amount) {
        if (!(level.getBlockEntity(b.shelf()) instanceof ChiseledBookShelfBlockEntity shelf)) return;
        ItemStack book = shelf.getItem(b.slot());
        int spent = book.getOrDefault(ModDataComponents.SPENT_POWER.get(), 0) + amount;
        if (spent >= bookPower(book)) {
            shelf.setItem(b.slot(), new ItemStack(Books.plain(Math.max(0, Books.tier(book)))));
            level.playSound(null, b.shelf(), SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED, SoundSource.BLOCKS, 0.6F, 1.0F);
        } else {
            book.set(ModDataComponents.SPENT_POWER.get(), spent);
            shelf.setChanged();
        }
    }

    private ItemStack bookAt(Book b) {
        return level.getBlockEntity(b.shelf()) instanceof ChiseledBookShelfBlockEntity shelf ? shelf.getItem(b.slot()) : ItemStack.EMPTY;
    }

    private Holder<Enchantment> enchantment(String id) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(id))).orElse(null);
    }

    /**
     * Ends the charging. With enchants charged, the finale follows: the last ribbon is pulled into the altar, the cube shatters and its
     * threads merge into the item, which then gets the enchants ({@link #finish}); a book that went missing part way ({@code reason}, a
     * lang key; author, 2026-11-23) keeps the enchants charged so far. With none charged the spin slows down at once: the cube is used
     * up unless nothing was rolled at all.
     */
    private void stop(String reason) {
        queue.clear();
        feeds.clear();
        if (!fixed.isEmpty()) {
            stopReason = reason == null ? "" : reason;
            enter(PedestalSpin.FINALE, TRAIL_TICKS + Balance.current().pedestal().finaleTicks());
            return;
        }
        Player player = player();
        if (failed == 0 && reason == null) tell(player, Component.translatable("message.enchantmod.pedestal.nothing"));
        else {
            inventory.setStackInSlot(CUBE, ItemStack.EMPTY);
            level.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            tell(player, Component.translatable(reason != null ? reason : "message.enchantmod.pedestal.failed"));
        }
        enter(PedestalSpin.COOLDOWN, Balance.current().pedestal().rampDown());
    }

    /** Ticks for a charged enchant's ribbon tail to be pulled into the altar; the finale starts with the last one. */
    public static final int TRAIL_TICKS = 40;

    /** Block event: the threads merged into the item and the enchants are fixed; the client bursts enchant glyphs out of the item. */
    private static final int FIXED_EVENT = 1;

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != FIXED_EVENT) return super.triggerEvent(id, param);
        if (level != null && level.isClientSide) burstIn = 0;
        return true;
    }

    private void burst() {
        Vec3 item = Vec3.atLowerCornerOf(worldPosition).add(0.5, 1.625, 0.5);
        for (int i = 0; i < 24; i++) {
            double ex = item.x + spread(0.3), ey = item.y + spread(0.3), ez = item.z + spread(0.3);
            level.addParticle(ModParticles.DRAIN_GLYPH.get(), ex, ey, ez, spread(2.4), spread(2.4), spread(2.4));
        }
    }

    /** A random offset in [-width / 2, width / 2). */
    private double spread(double width) {
        return (level.random.nextDouble() - 0.5) * width;
    }

    public void clientTick() {
        if (burstIn >= 0 && burstIn-- == 0) burst();
        if (!busy()) return;
        angle = (angle + speed(0) * MAX_DEGREES_PER_TICK) % 360;
        if (phaseTicks < phaseLength) phaseTicks++;
    }

    private void sync() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(i));
        }
    }

    private static void tell(Player player, Component message) {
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
        ListTag picked = new ListTag();
        for (Book b : books) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", b.shelf().asLong());
            t.putInt("slot", b.slot());
            picked.add(t);
        }
        tag.put("books", picked);
        ListTag feedList = new ListTag();
        for (Feed f : feeds) {
            CompoundTag t = new CompoundTag();
            t.putInt("book", f.book());
            t.putInt("amount", f.amount());
            feedList.add(t);
        }
        tag.put("feeds", feedList);
        ListTag trailList = new ListTag();
        for (Feed f : trail) {
            CompoundTag t = new CompoundTag();
            t.putInt("book", f.book());
            t.putInt("amount", f.amount());
            trailList.add(t);
        }
        tag.put("trail", trailList);
        ListTag queued = new ListTag();
        queue.forEach(id -> queued.add(StringTag.valueOf(id)));
        tag.put("queue", queued);
        ListTag done = new ListTag();
        fixed.forEach(f -> done.add(StringTag.valueOf(f)));
        tag.put("fixed", done);
        tag.putString("current", current);
        tag.putInt("current_level", currentLevel);
        tag.putInt("failed", failed);
        tag.putString("stop_reason", stopReason);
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
        books.clear();
        for (Tag t : tag.getList("books", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            books.add(new Book(BlockPos.of(c.getLong("pos")), c.getInt("slot")));
        }
        feeds.clear();
        for (Tag t : tag.getList("feeds", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            feeds.add(new Feed(c.getInt("book"), c.getInt("amount")));
        }
        trail.clear();
        for (Tag t : tag.getList("trail", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            trail.add(new Feed(c.getInt("book"), c.getInt("amount")));
        }
        queue.clear();
        for (Tag t : tag.getList("queue", Tag.TAG_STRING)) queue.add(t.getAsString());
        fixed.clear();
        for (Tag t : tag.getList("fixed", Tag.TAG_STRING)) fixed.add(t.getAsString());
        current = tag.getString("current");
        currentLevel = tag.getInt("current_level");
        failed = tag.getInt("failed");
        stopReason = tag.getString("stop_reason");
        chained = tag.getBoolean("chained");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
