package com.mamechin.enchantmod.blocks.scribing;

import com.mamechin.enchantmod.items.books.Books;
import com.mamechin.enchantmod.items.inkwell.EnchantInkwell;
import com.mamechin.enchantmod.items.quill.EnchantQuill;
import com.mamechin.enchantmod.registry.ModBlocks;
import com.mamechin.enchantmod.registry.ModMenus;
import com.mamechin.enchantmod.registry.ModTags;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * The scribing table's screen (author, 2026-12-08; a simple version until the redesign): the quill above the inkwell, eight book
 * slots, the player inventory, and the Scribe button (sent by the screen).
 */
public class ScribingTableMenu extends AbstractContainerMenu {
    /** Slot indexes: the quill and inkwell, the eight books, then the player's 36. */
    public static final int TOOL_SLOTS = 2, BOOKS_END = TOOL_SLOTS + BookScribing.MAX_BOOKS, PLAYER_END = BOOKS_END + 36;
    /**
     * Fable's scribing table GUI, version 6 (2026-12-09): the quill and inkwell side by side on top, the eight books in a fan under them,
     * 2 px apart (author: a 4 x 2 grid was "boring", gaps wanted).
     */
    public static final int QUILL_X = 67, INKWELL_X = 93, TOOLS_Y = 18;
    public static final int[] BOOKS_X = {10, 30, 50, 70, 90, 110, 130, 150}, BOOKS_Y = {52, 46, 42, 40, 40, 42, 46, 52};
    public static final int INVENTORY_Y = 104;

    private final ScribingTableBlockEntity table; // null when the client cannot find it
    private final ItemStackHandler inventory;
    private final ContainerLevelAccess access;

    /** Client side: the block entity is read from the position the server sent. */
    public ScribingTableMenu(int id, Inventory playerInventory, FriendlyByteBuf buffer) {
        this(id, playerInventory, playerInventory.player.level().getBlockEntity(buffer.readBlockPos()) instanceof ScribingTableBlockEntity t ? t : null,
                ContainerLevelAccess.NULL);
    }

    public ScribingTableMenu(int id, Inventory playerInventory, ScribingTableBlockEntity table, ContainerLevelAccess access) {
        super(ModMenus.SCRIBING_TABLE.get(), id);
        this.table = table;
        this.access = access;
        this.inventory = table == null ? new ItemStackHandler(2) : table.inventory();
        ItemStackHandler books = table == null ? new ItemStackHandler(BookScribing.MAX_BOOKS) : table.books();

        addSlot(new SlotItemHandler(inventory, ScribingTableBlockEntity.QUILL, QUILL_X, TOOLS_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModTags.QUILLS);
            }
        });
        addSlot(new SlotItemHandler(inventory, ScribingTableBlockEntity.INKWELL, INKWELL_X, TOOLS_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModTags.INKWELLS);
            }
        });
        for (int i = 0; i < BookScribing.MAX_BOOKS; i++) {
            addSlot(new SlotItemHandler(books, i, BOOKS_X[i], BOOKS_Y[i]) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return Books.isPlainBook(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                /** Books wait their turn while a run is on: more can go in, none come out. */
                @Override
                public boolean mayPickup(Player player) {
                    return !running();
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
    }

    public boolean running() {
        return table != null && table.running();
    }

    public int bookCount() {
        return table == null ? 0 : table.bookCount();
    }

    /** How many of the books the inkwell, quill and the player's levels pay for. */
    public int affordable(Player player) {
        return table == null ? 0 : table.affordable(player);
    }

    /** Ink per book with the inkwell in the table, or -1 without one. */
    public int mlPerBook() {
        return inventory.getStackInSlot(ScribingTableBlockEntity.INKWELL).getItem() instanceof EnchantInkwell well ? well.scribe().mlPerBook() : -1;
    }

    /** Levels per book with the quill in the table, or -1 without one. */
    public int xpPerBook() {
        ItemStack quill = inventory.getStackInSlot(ScribingTableBlockEntity.QUILL);
        return quill.getItem() instanceof EnchantQuill pen ? pen.scribe(quill).xpPerBook() : -1;
    }

    /** Levels the whole run costs (the books the ink can pay for), or -1 without both tools. */
    public int runLevels() {
        return table == null ? -1 : table.runLevels();
    }

    public boolean canStart(Player player) {
        return table != null && table.canStart(player);
    }

    /** Server side: starts writing the books one by one; the screen closes so the player can watch. */
    public void scribe(Player player) {
        if (table == null || !(player instanceof ServerPlayer server) || table.running()) return;
        if (table.start(player)) server.closeContainer();
        else player.displayClientMessage(Component.translatable("message.enchantmod.scribing_table.cannot_scribe"), true);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < BOOKS_END) moved = moveItemStackTo(stack, BOOKS_END, PLAYER_END, true);
        else if (Books.isPlainBook(stack)) moved = moveItemStackTo(stack, TOOL_SLOTS, BOOKS_END, false);
        else moved = moveItemStackTo(stack, 0, TOOL_SLOTS, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        // a run closes the screen for everyone who has it open: the table is locked while it scribes
        return (table == null || !table.running()) && stillValid(access, player, ModBlocks.SCRIBING_TABLE.get());
    }
}
