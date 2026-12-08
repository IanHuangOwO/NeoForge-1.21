package com.mamechin.enchantmod.blocks.scribing.client;

import com.mamechin.enchantmod.blocks.scribing.ScribeBooksPayload;
import com.mamechin.enchantmod.blocks.scribing.ScribingTableMenu;
import com.mamechin.enchantmod.client.gui.GuiArt;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The scribing table's screen, Fable's GUI version 6 (2026-12-09): the table's lapis cloth with a brass rim; quill and inkwell on top, the
 * eight books in a fan under them, and one brass Scribe button shaped like the enchanting table's options (orb, word, level cost at the
 * lower right). No title, no Inventory label, no cost or status text (author: the player sees which books were not scribed; too few levels
 * shows as a red cost and a disabled button, like the enchanting table). The cost is the whole run's: levels per book times the books the
 * ink can pay for.
 */
public class ScribingTableScreen extends AbstractContainerScreen<ScribingTableMenu> {
    private static final ResourceLocation BACKGROUND = GuiArt.gui("scribing_table/scribing_table");
    private static final ResourceLocation[] TOOL_GHOSTS = {GuiArt.gui("scribing_table/slot_quill"), GuiArt.gui("scribing_table/slot_inkwell")};
    private static final int BUTTON_X = 57, BUTTON_Y = 69;

    public ScribingTableScreen(ScribingTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = ScribingTableMenu.INVENTORY_Y + 82;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(new ScribeButton(leftPos + BUTTON_X, topPos + BUTTON_Y, menu));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        for (int i = 0; i < TOOL_GHOSTS.length; i++) {
            Slot slot = menu.slots.get(i);
            if (!slot.hasItem()) graphics.blit(TOOL_GHOSTS[i], leftPos + slot.x, topPos + slot.y, 0, 0, 16, 16, 16, 16);
        }
    }

    /** No text on the panel: everything is on the button. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    /**
     * The Scribe button, 62 x 17 (GUI version 7, 2026-12-09), after vanilla's enchanting option: the experience orb is painted into each
     * sprite at the left edge; the code draws the word centred on the button (author: "Scribe" in the middle), and the level cost per book
     * centred on its own spot at the right, so two digits grow both ways (author), with shadow: the levels of the whole run, green when
     * the player has them and red when not. Disabled while scribing, without tools, without ink for a book, or short of levels.
     */
    private static final class ScribeButton extends Button {
        private static final int W = 62, H = 17;
        private static final ResourceLocation NORMAL = GuiArt.gui("scribing_table/scribe_button"),
                HOVER = GuiArt.gui("scribing_table/scribe_button_hover"), DISABLED = GuiArt.gui("scribing_table/scribe_button_disabled");
        /** Label space in the sprite: x 15..46 (32 px, centred on the button), y 5. Cost: centred on x 54, level with the label (y 5). */
        private static final int LABEL_X = 15, LABEL_W = 32, LABEL_Y = 5, COST_CENTRE = 54, COST_Y = 5;
        private static final int LABEL = 0xFFF4E8C4, LABEL_HOVER = 0xFFFFFF80, LABEL_OFF = 0xFFA08C76, COST_OK = 0xFF80FF20, COST_SHORT = 0xFFFF6060;

        private final ScribingTableMenu menu;

        ScribeButton(int x, int y, ScribingTableMenu menu) {
            super(x, y, W, H, Component.translatable("gui.enchantmod.scribing_table.scribe"), b -> PacketDistributor.sendToServer(new ScribeBooksPayload()), DEFAULT_NARRATION);
            this.menu = menu;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            Minecraft mc = Minecraft.getInstance();
            Player player = mc.player;
            int xp = menu.runLevels(); // the whole run, not one book (author, 2026-12-09)
            active = player != null && menu.canStart(player);
            boolean hover = active && isHoveredOrFocused();
            graphics.blit(!active ? DISABLED : hover ? HOVER : NORMAL, getX(), getY(), 0, 0, W, H, W, H);
            int width = mc.font.width(getMessage());
            graphics.drawString(mc.font, getMessage(), getX() + LABEL_X + (LABEL_W - width) / 2, getY() + LABEL_Y, !active ? LABEL_OFF : hover ? LABEL_HOVER : LABEL, false);
            if (xp >= 0 && player != null) {
                String cost = Integer.toString(xp);
                boolean enough = player.getAbilities().instabuild || player.experienceLevel >= xp;
                graphics.drawString(mc.font, cost, getX() + COST_CENTRE - mc.font.width(cost) / 2, getY() + COST_Y, enough ? COST_OK : COST_SHORT, true);
            }
        }
    }
}
