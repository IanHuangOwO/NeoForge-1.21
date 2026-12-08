package com.mamechin.enchantmod.blocks.scribing;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mamechin.enchantmod.balance.Balance;

import com.mamechin.enchantmod.blocks.cauldron.CauldronBlockEntity;
import com.mamechin.enchantmod.items.books.Books;
import com.mamechin.enchantmod.items.inkwell.EnchantInkwell;
import com.mamechin.enchantmod.items.quill.EnchantQuill;
import com.mamechin.enchantmod.registry.ModBlockEntities;
import com.mamechin.enchantmod.registry.ModTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * What the scribing table holds: an inkwell, a quill and up to eight plain books, kept when the screen closes (author, 2026-12-08).
 * The books wander in the 3 x 3 x 5 space over the table while they wait ({@link BookFloat}). Scribe starts a run that writes them
 * one at a time (author, 2026-12-08): a random book flies down onto the table, opens, and shines from common up to its rolled rarity,
 * then drops as the enchanted book; each book pays its ink and levels as it is picked, and the run stops when they run out. The
 * table stays usable meanwhile; books cannot be taken out while it runs.
 */
public class ScribingTableBlockEntity extends BlockEntity implements MenuProvider {
    public static final int INKWELL = 0, QUILL = 1;

    /** Height of the table's top surface in px; the model, its shape and every height the renderer uses follow it. */
    public static final int TOP_PX = 10; // revision 4 (author, 2026-12-08: the top slab 2 px thinner); was 12
    /** Height of the table's top above its block, in blocks. */
    public static final double TOP = TOP_PX / 16.0;
    /**
     * Where the book being written lies, from the table's top middle, as modelled facing north: 2 px toward the front, the middle
     * of the framed book area (Fable's revision 4, 2026-12-08). {@link #deskOffset()} turns it with the table.
     */
    public static final Vec3 DESK = new Vec3(0, 0.2, -2.0 / 16);

    /**
     * The book being written: what it becomes, its rarity (0 common to 3 very rare), the slot it came from (its float path), the
     * game time it left the air, and where it was then (from the table's top middle).
     */
    public record Writing(ItemStack result, int rarity, int slot, long start, Vec3 from) {}

    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == INKWELL ? stack.is(ModTags.INKWELLS) : stack.is(ModTags.QUILLS);
        }

        @Override
        protected void onContentsChanged(int slot) {
            sync(); // the inkwell and quill are drawn on the table
        }
    };

    private final ItemStackHandler books = new ItemStackHandler(BookScribing.MAX_BOOKS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return Books.isPlainBook(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            sync(); // the floating books show what is in the slots
        }
    };

    private boolean running;
    private UUID scriber;      // whose levels pay; the run stops when they are gone
    private Writing writing;   // the book on the table, or null between books
    private int inkCreditMl;   // ink paid for but not used yet (an inkwell spends whole 10 ml uses)

    public ScribingTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SCRIBING_TABLE.get(), pos, state);
    }

    public ItemStackHandler inventory() {
        return inventory;
    }

    public ItemStackHandler books() {
        return books;
    }

    /** True while a run is writing books; books cannot be taken out then. */
    public boolean running() {
        return running;
    }

    /** The book on the table, or null. */
    public Writing writing() {
        return writing;
    }

    /** Quarter turns clockwise (seen from above) from the north-facing model: north 0, east 1, south 2, west 3, as the blockstate. */
    public int quarterTurns() {
        BlockState state = getBlockState();
        if (!state.hasProperty(ScribingTableBlock.FACING)) return 0;
        return switch (state.getValue(ScribingTableBlock.FACING)) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** A vector given for the north-facing model, turned to this table's facing (about the vertical). */
    public Vec3 turned(Vec3 v) {
        Vec3 r = v;
        for (int i = 0; i < quarterTurns(); i++) r = new Vec3(-r.z, r.y, r.x); // a quarter turn clockwise seen from above
        return r;
    }

    /** {@link #DESK} turned with the table. */
    public Vec3 deskOffset() {
        return turned(DESK);
    }

    /** The middle of the table's top, in world coordinates. */
    public Vec3 topMiddle() {
        return Vec3.atBottomCenterOf(worldPosition).add(0, TOP, 0);
    }

    /** Where the book in a slot floats at a time, from the table's top middle ({@link BookFloat}). */
    public Vec3 floatSpot(int slot, double time) {
        double[] p = BookFloat.at(BookFloat.seed(worldPosition.asLong(), slot), time);
        return new Vec3(p[0], p[1], p[2]);
    }

    public static Balance.Scribing pace() {
        return Balance.current().scribing();
    }

    /** Plain books in the book slots. */
    public int bookCount() {
        int n = 0;
        for (int i = 0; i < books.getSlots(); i++) if (!books.getStackInSlot(i).isEmpty()) n++;
        return n;
    }

    /** How many of the books in the slots the inkwell, quill and the player's levels pay for. */
    public int affordable(Player player) {
        ItemStack inkwell = inventory.getStackInSlot(INKWELL), quill = inventory.getStackInSlot(QUILL);
        if (!(inkwell.getItem() instanceof EnchantInkwell well) || !(quill.getItem() instanceof EnchantQuill pen)) return 0;
        return BookScribing.affordable(bookCount(), EnchantInkwell.remaining(inkwell), well.scribe().mlPerBook(), CauldronBlockEntity.INK_ML_PER_USE,
                player.experienceLevel, pen.scribe(quill).xpPerBook(), player.hasInfiniteMaterials());
    }

    /** How many of the waiting books the ink in the inkwell can pay for, whatever the player's levels; 0 without both tools. */
    public int inkBooks() {
        ItemStack inkwell = inventory.getStackInSlot(INKWELL), quill = inventory.getStackInSlot(QUILL);
        if (!(inkwell.getItem() instanceof EnchantInkwell well) || !(quill.getItem() instanceof EnchantQuill pen)) return 0;
        return BookScribing.affordable(bookCount(), EnchantInkwell.remaining(inkwell), well.scribe().mlPerBook(), CauldronBlockEntity.INK_ML_PER_USE,
                Integer.MAX_VALUE, pen.scribe(quill).xpPerBook(), false);
    }

    /**
     * Levels the whole run costs: per book, times the books the ink can pay for (author, 2026-12-09: the button shows the total, and
     * when the ink is short, the most the ink can scribe). -1 without both tools.
     */
    public int runLevels() {
        ItemStack quill = inventory.getStackInSlot(QUILL);
        if (!(inventory.getStackInSlot(INKWELL).getItem() instanceof EnchantInkwell) || !(quill.getItem() instanceof EnchantQuill pen)) return -1;
        return pen.scribe(quill).xpPerBook() * inkBooks();
    }

    /** Whether this player can start a run: some book the ink can pay for, and levels for all of them (like the enchanting table). */
    public boolean canStart(Player player) {
        int levels = runLevels();
        if (running || levels < 0) return false;
        if (player.hasInfiniteMaterials()) return bookCount() > 0; // creative pays nothing, as in the run
        return inkBooks() > 0 && player.experienceLevel >= levels;
    }

    /** Server side: starts a run paid by this player. Returns false when it cannot start ({@link #canStart}). */
    public boolean start(Player player) {
        if (level == null || level.isClientSide || !canStart(player)) return false;
        running = true;
        scriber = player.getUUID();
        level.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 0.8F);
        sync();
        return true;
    }

    private void stop(Player player, String message) {
        running = false;
        scriber = null;
        if (player != null && message != null) player.displayClientMessage(Component.translatable(message), true);
        sync();
    }

    /** Picks a random waiting book, pays for it and sends it down to the table; stops the run when there is none or no payment. */
    private void startNext(ServerLevel server) {
        Player player = scriber == null ? null : server.getServer().getPlayerList().getPlayer(scriber);
        List<Integer> waiting = new ArrayList<>();
        for (int i = 0; i < books.getSlots(); i++) if (!books.getStackInSlot(i).isEmpty()) waiting.add(i);
        if (player == null) {
            stop(null, null);
            return;
        }
        if (waiting.isEmpty()) {
            stop(player, "message.enchantmod.scribing_table.done");
            return;
        }
        ItemStack inkwell = inventory.getStackInSlot(INKWELL).copy(), quill = inventory.getStackInSlot(QUILL);
        if (!(inkwell.getItem() instanceof EnchantInkwell well) || !(quill.getItem() instanceof EnchantQuill pen)) {
            stop(player, "message.enchantmod.scribing_table.cannot_scribe");
            return;
        }
        var rite = pen.scribe(quill);
        boolean free = player.hasInfiniteMaterials();
        int ml = Math.max(0, well.scribe().mlPerBook() - inkCreditMl);
        int uses = BookScribing.inkUses(1, ml, CauldronBlockEntity.INK_ML_PER_USE);
        if (!free && (uses > EnchantInkwell.remaining(inkwell) || player.experienceLevel < rite.xpPerBook())) {
            stop(player, "message.enchantmod.scribing_table.cannot_scribe");
            return;
        }
        if (!free) {
            EnchantInkwell.spend(inkwell, uses);
            inventory.setStackInSlot(INKWELL, inkwell);
            inkCreditMl = inkCreditMl + uses * CauldronBlockEntity.INK_ML_PER_USE - well.scribe().mlPerBook();
            player.giveExperienceLevels(-rite.xpPerBook());
        }
        RandomSource random = server.random;
        int slot = waiting.get(random.nextInt(waiting.size()));
        ItemStack book = books.getStackInSlot(slot);
        int rarity = BookScribing.rarity(rite.rarityOdds(), random.nextInt(BookScribing.oddsTotal(rite.rarityOdds())));
        List<Holder<Enchantment>> pool = enchantPool();
        Holder<Enchantment> enchant = null;
        for (int r = rarity; r >= 0 && enchant == null; r--) { // no enchant of that rarity: the next lower one
            int want = r;
            List<Holder<Enchantment>> of = pool.stream().filter(h -> BookScribing.rarityOfWeight(h.value().getWeight()) == want).toList();
            if (!of.isEmpty()) {
                enchant = of.get(random.nextInt(of.size()));
                rarity = r;
            }
        }
        ItemStack result = new ItemStack(Books.enchanted(Books.tier(book)));
        if (enchant != null) {
            ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            stored.set(enchant, 1 + random.nextInt(enchant.value().getMaxLevel()));
            result.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
            Books.trim(result);
        }
        long now = server.getGameTime();
        writing = new Writing(result, rarity, slot, now, floatSpot(slot, now));
        books.setStackInSlot(slot, ItemStack.EMPTY); // syncs, with the writing set
    }

    /** The enchantments the scribing table can roll: those the enchanting table offers, else every one. */
    private List<Holder<Enchantment>> enchantPool() {
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        return registry.getTag(EnchantmentTags.IN_ENCHANTING_TABLE).map(set -> set.stream().toList())
                .orElseGet(() -> registry.holders().map(h -> (Holder<Enchantment>) h).toList());
    }

    /** Moves the run on: the book on the table plays its steps and drops at the end; then the next one is picked. */
    public void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        if (writing == null) {
            if (running) startNext(server);
            return;
        }
        Balance.Scribing pace = pace();
        long t = server.getGameTime() - writing.start();
        int shineStart = pace.flyTicks() + pace.openTicks();
        if (t == pace.flyTicks()) server.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (t >= shineStart && (t - shineStart) % pace.stepTicks() == 0 && (t - shineStart) / pace.stepTicks() <= writing.rarity()) {
            int step = (int) ((t - shineStart) / pace.stepTicks()); // each rarity reached chimes a little higher
            server.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 0.8F + 0.25F * step);
        }
        if (t >= pace.bookTicks(writing.rarity())) {
            Vec3 at = topMiddle().add(deskOffset());
            ItemEntity item = new ItemEntity(level, at.x, at.y + 0.1, at.z, writing.result().copy());
            item.setDeltaMovement((server.random.nextDouble() - 0.5) * 0.1, 0.25, (server.random.nextDouble() - 0.5) * 0.1);
            level.addFreshEntity(item);
            server.sendParticles(ParticleTypes.ENCHANT, at.x, at.y + 0.2, at.z, 16, 0.2, 0.2, 0.2, 0.4);
            writing = null;
            sync();
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(i));
        }
        for (int i = 0; i < books.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), books.getStackInSlot(i));
        }
        if (writing != null) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), writing.result().copy()); // already paid for
        writing = null;
        running = false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.enchantmod.scribing_table");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new ScribingTableMenu(id, playerInventory, this, ContainerLevelAccess.create(level, worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShown(tag, registries);
        if (scriber != null) tag.putUUID("scriber", scriber);
        tag.putInt("ink_credit", inkCreditMl);
    }

    /** What clients draw: the inkwell and quill, the waiting books, whether a run is on, and the book being written. */
    private void saveShown(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("items", inventory.serializeNBT(registries));
        tag.put("books", books.serializeNBT(registries));
        tag.putBoolean("running", running);
        if (writing != null) {
            CompoundTag c = new CompoundTag();
            c.put("result", writing.result().save(registries));
            c.putInt("rarity", writing.rarity());
            c.putInt("slot", writing.slot());
            c.putLong("start", writing.start());
            putVec(c, "from", writing.from());
            tag.put("writing", c);
        }
    }

    private static void putVec(CompoundTag tag, String key, Vec3 v) {
        CompoundTag c = new CompoundTag();
        c.putDouble("x", v.x);
        c.putDouble("y", v.y);
        c.putDouble("z", v.z);
        tag.put(key, c);
    }

    private static Vec3 getVec(CompoundTag tag, String key) {
        CompoundTag c = tag.getCompound(key);
        return new Vec3(c.getDouble("x"), c.getDouble("y"), c.getDouble("z"));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) inventory.deserializeNBT(registries, tag.getCompound("items")); // update packets carry only what is shown
        if (tag.contains("books")) { // keep the handler at MAX_BOOKS slots, whatever size was saved (it held ten before 2026-12-08)
            CompoundTag saved = tag.getCompound("books").copy();
            saved.remove("Size");
            books.deserializeNBT(registries, saved);
        }
        running = tag.getBoolean("running");
        writing = null;
        if (tag.contains("writing")) {
            CompoundTag c = tag.getCompound("writing");
            writing = new Writing(ItemStack.parseOptional(registries, c.getCompound("result")), c.getInt("rarity"), c.getInt("slot"), c.getLong("start"), getVec(c, "from"));
        }
        if (tag.hasUUID("scriber")) scriber = tag.getUUID("scriber");
        if (tag.contains("ink_credit")) inkCreditMl = tag.getInt("ink_credit");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShown(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
