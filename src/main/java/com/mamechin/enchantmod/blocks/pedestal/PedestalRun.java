package com.mamechin.enchantmod.blocks.pedestal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.mamechin.enchantmod.balance.Balance;
import com.mamechin.enchantmod.balance.PedestalBalance;
import com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity;
import com.mamechin.enchantmod.enchanting.CubeContents;
import com.mamechin.enchantmod.items.books.Books;
import com.mamechin.enchantmod.registry.ModDataComponents;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChiseledBookShelfBlockEntity;

/**
 * One enchanting at a pedestal, from the books picked to the enchants fixed (moved out of {@link PedestalBlockEntity}, which keeps the
 * phases, the scan and the queue at the altar): the cube's fitting enchants are rolled and charged one at a time, their power drawn from
 * the picked books ({@link PedestalPower#allot}), and fixed onto the item at the end of the finale. A transmutation (author, 2026-12-09:
 * a raw copper block and an empty tier 0 cube make a raw orichalcum block) runs the same way as one charge of a fixed power, and the item turns into
 * the result at the end of the finale. Its fields are saved and synced with the pedestal, under the same keys as before the split.
 */
final class PedestalRun {
    /** A picked book: its shelf and slot. */
    record Book(BlockPos shelf, int slot) {}

    /** What book {@code book} (an index into {@link #books}) gives to the enchant charging now. */
    record Feed(int book, int amount) {}

    /** The queue entry of a transmutation; not an enchantment id, so {@link #enchantment} finds nothing for it. */
    private static final String TRANSMUTE = "#transmute";

    private final PedestalBlockEntity pedestal;
    /** The transmutation in progress: what the item becomes (item id) and its power; empty when enchanting. */
    private String transmuteResult = "";
    private int transmutePower;
    /** The books picked to pay for the enchanting in progress, in the order they are drawn from. Synced (the client draws ribbons from them). */
    final List<Book> books = new ArrayList<>();
    /** The cube's enchants still to charge, in order, as enchantment ids. */
    private final List<String> queue = new ArrayList<>();
    /** The enchant charging now (id and rolled level), and how much each book gives to it. Synced. */
    private String current = "";
    private int currentLevel;
    final List<Feed> feeds = new ArrayList<>();
    /** The feeds of the enchant fixed last: its ribbons' tails are still being drawn in early in the next phase (synced). */
    final List<Feed> trail = new ArrayList<>();
    /** Enchants fixed so far (id and level), and rolls that gave nothing. */
    private final List<String> fixed = new ArrayList<>();
    private int failed;
    /** Why the enchanting stopped early (a lang key), said at the end of the finale instead of the result; empty when it ran through. */
    private String stopReason = "";

    PedestalRun(PedestalBlockEntity pedestal) {
        this.pedestal = pedestal;
    }

    private Level level() {
        return pedestal.getLevel();
    }

    private static PedestalBalance tuning() {
        return Balance.current().pedestal();
    }

    /** How many enchants are fixed so far. */
    int fixedCount() {
        return fixed.size();
    }

    /** The cube's enchants the item can take now (it supports them and they do not clash with what it has), with their holders. */
    List<Map.Entry<CubeContents.Entry, Holder<Enchantment>>> fitting(ItemStack target, CubeContents contents) {
        var registry = level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var have = EnchantmentHelper.getEnchantmentsForCrafting(target).keySet();
        List<Map.Entry<CubeContents.Entry, Holder<Enchantment>>> out = new ArrayList<>();
        for (CubeContents.Entry entry : contents.entries()) {
            Holder<Enchantment> holder = registry.get(ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.parse(entry.enchantment()))).orElse(null);
            if (holder != null && holder.value().canEnchant(target) && EnchantmentHelper.isEnchantmentCompatible(have, holder)) out.add(Map.entry(entry, holder));
        }
        return out;
    }

    /**
     * Picks the books for the fitting enchants {@code fits} and resets the run. Random enchanted books are picked, up to
     * {@code books_per_shelf} from each of {@code shelves}, the shelves in a random order; they must hold enough power for every fitting
     * enchant at the highest level it can roll (author, 2026-11-23: checked up front). False, with the player told why, when they do not.
     */
    boolean prepare(List<Map.Entry<CubeContents.Entry, Holder<Enchantment>>> fits, List<BlockPos> shelves, Player player) {
        int cost = fits.stream().mapToInt(e -> tuning().cost(e.getKey().enchantment(), e.getKey().chances().stream().mapToInt(CubeContents.Chance::level).max().orElse(0))).sum();
        if (!pick(cost, shelves, player)) return false;
        transmuteResult = "";
        fits.forEach(e -> queue.add(e.getKey().enchantment()));
        return true;
    }

    /** Picks the books for a transmutation into {@code result} (item id) costing {@code power}, like {@link #prepare}. */
    boolean prepareTransmute(String result, int power, List<BlockPos> shelves, Player player) {
        if (!pick(power, shelves, player)) return false;
        transmuteResult = result;
        transmutePower = power;
        queue.add(TRANSMUTE);
        return true;
    }

    /** Picks books holding {@code cost} power and resets the run with an empty queue; false, with the player told why, when they cannot. */
    private boolean pick(int cost, List<BlockPos> shelves, Player player) {
        Level level = level();
        List<BlockPos> order = new ArrayList<>(shelves);
        Util.shuffle(order, level.random);
        List<Book> picked = new ArrayList<>();
        long available = 0;
        for (BlockPos pos : order) {
            if (level.getBlockEntity(pos) instanceof CreativeShelfBlockEntity) {
                // a creative bookshelf gives as many endless books as a shelf may give, one per slot for the ribbons
                for (int slot = 0; slot < Math.min(6, tuning().booksPerShelf()); slot++) picked.add(new Book(pos, slot));
                available = CreativeShelfBlockEntity.INFINITE;
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof ChiseledBookShelfBlockEntity shelf)) continue;
            List<Integer> slots = new ArrayList<>();
            for (int slot = 0; slot < shelf.getContainerSize(); slot++) if (BookPower.remaining(shelf.getItem(slot)) > 0) slots.add(slot);
            Util.shuffle(slots, level.random);
            for (int slot : slots.subList(0, Math.min(slots.size(), tuning().booksPerShelf()))) {
                picked.add(new Book(pos, slot));
                available += BookPower.remaining(shelf.getItem(slot));
            }
        }
        if (available < cost) {
            PedestalBlockEntity.tell(player, Component.translatable("message.enchantmod.pedestal.not_enough", (int) available, cost));
            return false;
        }
        books.clear();
        books.addAll(picked);
        queue.clear();
        feeds.clear();
        trail.clear();
        fixed.clear();
        failed = 0;
        current = "";
        PedestalBlockEntity.tell(player, Component.translatable("message.enchantmod.pedestal.started", cost, picked.size()));
        return true;
    }

    /** The warm-up or a charge is over: fixes the enchant charged (if any) and charges the next. */
    void advance(boolean charged) {
        if (charged && !fixCurrent()) return;
        nextEnchant();
    }

    /** The run is over and the spin has slowed down. */
    void clearFeeds() {
        feeds.clear();
    }

    /**
     * Rolls the next enchant in the queue and starts charging it: its cost at the rolled level ({@link PedestalBalance#cost}), drawn from the picked
     * books in order, each giving only what is still needed ({@link PedestalPower#allot}). An enchant that rolls nothing, or that clashes
     * with one charged just now, is skipped. When the queue is empty the enchanting ends.
     */
    private void nextEnchant() {
        ItemStack target = pedestal.inventory().getStackInSlot(PedestalBlockEntity.ITEM), cube = pedestal.inventory().getStackInSlot(PedestalBlockEntity.CUBE);
        CubeContents contents = cube.getOrDefault(ModDataComponents.CUBE_CONTENTS.get(), CubeContents.EMPTY);
        while (!queue.isEmpty()) {
            String id = queue.remove(0);
            if (id.equals(TRANSMUTE)) { // charged like one enchant, no roll
                if (target.isEmpty()) continue;
                charge(id, 0, transmutePower);
                return;
            }
            Holder<Enchantment> holder = enchantment(id);
            CubeContents.Entry entry = contents.entries().stream().filter(e -> e.enchantment().equals(id)).findFirst().orElse(null);
            if (holder == null || entry == null || target.isEmpty() || !EnchantmentHelper.isEnchantmentCompatible(haveAndCharged(target), holder)) continue;
            int rolled = entry.roll(level().random.nextDouble());
            if (rolled <= 0) {
                failed++;
                continue;
            }
            charge(id, rolled, tuning().cost(id, rolled));
            return;
        }
        stop(null);
    }

    /**
     * Starts charging {@code id} at {@code level} for {@code cost} power, drawn from the picked books in order. False when the books no
     * longer hold it (a book went missing): the run stops.
     */
    private boolean charge(String id, int level, int cost) {
        int[] remaining = new int[books.size()];
        for (int i = 0; i < books.size(); i++) remaining[i] = remaining(books.get(i));
        int[] taken = PedestalPower.allot(remaining, cost);
        if (taken == null) {
            stop("message.enchantmod.pedestal.lost_book");
            return false;
        }
        feeds.clear();
        for (int i = 0; i < taken.length; i++) if (taken[i] > 0) feeds.add(new Feed(i, taken[i]));
        current = id;
        currentLevel = level;
        pedestal.enter(PedestalSpin.CHARGE, PedestalSpin.chargeTicks(feeds.size(), tuning().drainTicksPerBook(), tuning().maxChargeTicks()));
        return true;
    }

    /** The item's enchantments and those charged so far, which are only fixed onto it at the end of the finale. */
    private Set<Holder<Enchantment>> haveAndCharged(ItemStack target) {
        Set<Holder<Enchantment>> have = new HashSet<>(EnchantmentHelper.getEnchantmentsForCrafting(target).keySet());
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
        if (current.equals(TRANSMUTE) || enchantment(current) != null) {
            fixed.add(current + "|" + currentLevel);
            level().playSound(null, pedestal.getBlockPos(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return true;
    }

    /** End of the finale: the threads have merged into the item, so every charged enchant is fixed onto it, then the spin slows down. */
    void finish() {
        ItemStack target = pedestal.inventory().getStackInSlot(PedestalBlockEntity.ITEM);
        List<Component> names = new ArrayList<>();
        Component transmuted = null;
        for (String f : fixed) {
            String[] parts = f.split("\\|");
            if (parts[0].equals(TRANSMUTE)) { // the item turns into the result
                Item result = BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(transmuteResult)).orElse(Items.AIR);
                if (target.isEmpty() || result == Items.AIR) continue;
                target = new ItemStack(result);
                transmuted = target.getHoverName();
                continue;
            }
            Holder<Enchantment> holder = enchantment(parts[0]);
            if (holder == null || target.isEmpty()) continue;
            int lvl = Integer.parseInt(parts[1]);
            EnchantmentHelper.updateEnchantments(target, enchants -> enchants.upgrade(holder, lvl));
            names.add(Enchantment.getFullname(holder, lvl));
        }
        if (!target.isEmpty()) pedestal.inventory().setStackInSlot(PedestalBlockEntity.ITEM, target); // updateEnchantments changed the stack in place; this resyncs the client
        level().playSound(null, pedestal.getBlockPos(), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 1.2F);
        pedestal.fixedEvent();
        PedestalBlockEntity.tell(pedestal.player(), !stopReason.isEmpty() ? Component.translatable(stopReason)
                : transmuted != null ? Component.translatable("message.enchantmod.pedestal.transmuted", transmuted)
                : Component.translatable("message.enchantmod.pedestal.done", ComponentUtils.formatList(names, Component.literal(", "))));
        stopReason = "";
        transmuteResult = "";
        pedestal.enter(PedestalSpin.COOLDOWN, tuning().rampDown());
    }

    /** What a picked book has left to give: endless on a creative bookshelf. */
    private int remaining(Book b) {
        return level().getBlockEntity(b.shelf()) instanceof CreativeShelfBlockEntity ? CreativeShelfBlockEntity.INFINITE : BookPower.remaining(bookAt(b));
    }

    /** Draws {@code amount} power from a book: it remembers what was spent, and turns into a plain book of its tier once empty. */
    private void spend(Book b, int amount) {
        if (!(level().getBlockEntity(b.shelf()) instanceof ChiseledBookShelfBlockEntity shelf)) return;
        ItemStack book = shelf.getItem(b.slot());
        int spent = book.getOrDefault(ModDataComponents.SPENT_POWER.get(), 0) + amount;
        if (spent >= BookPower.of(book)) {
            shelf.setItem(b.slot(), new ItemStack(Books.plain(Math.max(0, Books.tier(book)))));
            level().playSound(null, b.shelf(), SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED, SoundSource.BLOCKS, 0.6F, 1.0F);
        } else {
            book.set(ModDataComponents.SPENT_POWER.get(), spent);
            shelf.setChanged();
        }
    }

    private ItemStack bookAt(Book b) {
        return level().getBlockEntity(b.shelf()) instanceof ChiseledBookShelfBlockEntity shelf ? shelf.getItem(b.slot()) : ItemStack.EMPTY;
    }

    private Holder<Enchantment> enchantment(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id); // null for the transmutation entry
        if (rl == null) return null;
        return level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(ResourceKey.create(Registries.ENCHANTMENT, rl)).orElse(null);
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
            pedestal.enter(PedestalSpin.FINALE, PedestalBlockEntity.TRAIL_TICKS + tuning().finaleTicks());
            return;
        }
        Player player = pedestal.player();
        if (failed == 0 && reason == null) PedestalBlockEntity.tell(player, Component.translatable("message.enchantmod.pedestal.nothing"));
        else {
            pedestal.inventory().setStackInSlot(PedestalBlockEntity.CUBE, ItemStack.EMPTY);
            level().playSound(null, pedestal.getBlockPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            PedestalBlockEntity.tell(player, Component.translatable(reason != null ? reason : "message.enchantmod.pedestal.failed"));
        }
        pedestal.enter(PedestalSpin.COOLDOWN, tuning().rampDown());
    }

    void save(CompoundTag tag) {
        ListTag picked = new ListTag();
        for (Book b : books) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", b.shelf().asLong());
            t.putInt("slot", b.slot());
            picked.add(t);
        }
        tag.put("books", picked);
        tag.put("feeds", saveFeeds(feeds));
        tag.put("trail", saveFeeds(trail));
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
        tag.putString("transmute_result", transmuteResult);
        tag.putInt("transmute_power", transmutePower);
    }

    void load(CompoundTag tag) {
        books.clear();
        for (Tag t : tag.getList("books", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            books.add(new Book(BlockPos.of(c.getLong("pos")), c.getInt("slot")));
        }
        loadFeeds(tag.getList("feeds", Tag.TAG_COMPOUND), feeds);
        loadFeeds(tag.getList("trail", Tag.TAG_COMPOUND), trail);
        queue.clear();
        for (Tag t : tag.getList("queue", Tag.TAG_STRING)) queue.add(t.getAsString());
        fixed.clear();
        for (Tag t : tag.getList("fixed", Tag.TAG_STRING)) fixed.add(t.getAsString());
        current = tag.getString("current");
        currentLevel = tag.getInt("current_level");
        failed = tag.getInt("failed");
        stopReason = tag.getString("stop_reason");
        transmuteResult = tag.getString("transmute_result");
        transmutePower = tag.getInt("transmute_power");
    }

    private static ListTag saveFeeds(List<Feed> list) {
        ListTag out = new ListTag();
        for (Feed f : list) {
            CompoundTag t = new CompoundTag();
            t.putInt("book", f.book());
            t.putInt("amount", f.amount());
            out.add(t);
        }
        return out;
    }

    private static void loadFeeds(ListTag list, List<Feed> into) {
        into.clear();
        for (Tag t : list) {
            CompoundTag c = (CompoundTag) t;
            into.add(new Feed(c.getInt("book"), c.getInt("amount")));
        }
    }
}
