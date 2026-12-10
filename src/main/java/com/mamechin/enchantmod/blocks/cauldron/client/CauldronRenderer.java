package com.mamechin.enchantmod.blocks.cauldron.client;

import java.util.List;

import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.blocks.cauldron.CauldronTier0;
import com.mamechin.enchantmod.blocks.cauldron.CauldronBlockEntity;
import com.mamechin.enchantmod.blocks.cauldron.CauldronContent;
import com.mamechin.enchantmod.blocks.cauldron.brewing.CauldronBrewingRecipe;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Stored ingredients hover in the block above the cauldron, one entry per item type with a count at its
 * bottom-right, bobbing mostly up/down with a slight sideways wobble. When a brew starts they rise and
 * dive into the liquid one after another.
 */
public class CauldronRenderer implements BlockEntityRenderer<CauldronBlockEntity> {
    private static final float ITEM_SCALE = 0.45F;
    private static final float MAX_DRIFT_XZ = 0.25F; // furthest the item strays sideways from its anchor
    private static final float MAX_DRIFT_Y = 0.5F;   // furthest it strays up or down
    private static final float LIQUID_ALPHA = 190.0F / 255.0F; // how see-through the liquid is (1 = solid)
    private static final float SPACING = 0.5F;
    private static final float TEXT_SCALE = 0.016F;

    private static final float RISE_TICKS = 8.0F;    // lift off
    private static final float DIVE_TICKS = 14.0F;   // fall into the liquid
    private static final float STAGGER_TICKS = 3.0F; // delay between item types

    /** An item brew's result: grows from this size to {@link #SOLID_SIZE} (blocks) on the cauldron floor as the liquid sets round it. */
    private static final float SOLID_START = 0.1F, SOLID_SIZE = 0.5F;

    private final ItemRenderer itemRenderer;
    private final Font font;

    public CauldronRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
        this.font = context.getFont();
    }

    @Override
    public void render(CauldronBlockEntity cauldron, float partialTick, PoseStack pose,
            MultiBufferSource buffer, int ignoredLight, int overlay) {
        var level = cauldron.getLevel();
        if (level == null) return;

        float time = level.getGameTime() + partialTick;
        boolean brewing = cauldron.getBlockState().getValue(CauldronTier0.CONTENT) == CauldronContent.BREWING;
        // Client-only animation clock: starts when we first see the BREWING state, resets when it ends.
        if (!brewing) {
            cauldron.view.brewAnimStart = -1;
        } else if (cauldron.view.brewAnimStart < 0) {
            cauldron.view.brewAnimStart = time - cauldron.getProgress(); // joins a running brew at the right point
        }

        CauldronBrewingRecipe recipe = brewing ? activeRecipe(cauldron, level) : null;
        renderLiquid(cauldron, level, pose, buffer, ignoredLight, time, recipe);
        renderSolid(cauldron, level, pose, buffer, ignoredLight, time, recipe);

        List<ItemStack> types = cauldron.view.types(cauldron.inventory);
        List<Integer> counts = cauldron.view.counts(cauldron.inventory);
        if (types.isEmpty()) return;

        int light = LevelRenderer.getLightColor(level, cauldron.getBlockPos().above());
        float camYaw = Minecraft.getInstance().gameRenderer.getMainCamera().getYRot();
        int lvl = cauldron.getBlockState().getValue(CauldronTier0.LEVEL);
        float surface = cauldron.size().surface(lvl);
        float spacing = types.size() == 1 ? 0 : Math.min(SPACING, 0.9F / (types.size() - 1));

        for (int i = 0; i < types.size(); i++) {
            // Drift: three sines of unrelated frequencies per axis give a smooth, non-repeating wander,
            // bounded by MAX_DRIFT_XZ / MAX_DRIFT_Y around the anchor. Seeded per item and per cauldron.
            float seed = i * 1.7F + (cauldron.getBlockPos().hashCode() % 1000) * 0.37F;
            float dx = MAX_DRIFT_XZ * wander(time, seed, 0.031F, 0.047F, 0.019F);
            float dz = MAX_DRIFT_XZ * wander(time, seed + 11.0F, 0.037F, 0.023F, 0.053F);
            float dy = MAX_DRIFT_Y * wander(time, seed + 23.0F, 0.043F, 0.029F, 0.061F);
            float x = 0.5F + dx;
            float z = 0.5F + dz;
            float y = cauldron.size().hoverHeight() + dy; // centre of the block above
            float local = (i - (types.size() - 1) / 2.0F) * spacing;          // along the viewer's right
            float scale = 1.0F;
            boolean showCount = true;

            if (brewing) {
                float t = time - cauldron.view.brewAnimStart - i * STAGGER_TICKS;
                if (t >= RISE_TICKS + DIVE_TICKS) continue; // already swallowed
                if (t >= 0) {
                    showCount = false;
                    if (t < RISE_TICKS) {
                        float u = t / RISE_TICKS;
                        y += 0.35F * (1 - (1 - u) * (1 - u)); // ease out
                    } else {
                        float u = (t - RISE_TICKS) / DIVE_TICKS;
                        float e = u * u; // ease in
                        float top = y + 0.35F;
                        y = Mth.lerp(e, top, surface);
                        x = 0.5F + dx * (1 - e); // pull back over the liquid so the dive lands inside the cauldron
                        z = 0.5F + dz * (1 - e);
                        local = Mth.lerp(e, local, 0.0F);
                        scale = 1.0F - 0.7F * e;
                    }
                }
            }

            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F - camYaw)); // face the camera
            pose.translate(local, 0, 0);

            pose.pushPose();
            pose.scale(ITEM_SCALE * scale, ITEM_SCALE * scale, ITEM_SCALE * scale);
            itemRenderer.renderStatic(types.get(i), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                    pose, buffer, level, i + (int) cauldron.getBlockPos().asLong());
            pose.popPose();

            int count = counts.get(i);
            if (count > 1 && showCount) {
                String text = Integer.toString(count);
                float half = ITEM_SCALE * 0.5F / TEXT_SCALE; // item half-size in text pixels
                pose.translate(0, 0, 0.03F);
                pose.scale(TEXT_SCALE, -TEXT_SCALE, TEXT_SCALE);
                font.drawInBatch(text, half - font.width(text), half - 8, 0xFFFFFF, true, pose.last().pose(), buffer,
                        Font.DisplayMode.NORMAL, 0, light);
            }
            pose.popPose();
        }
    }

    /**
     * The liquid itself: one translucent layer drawn every frame (no block model, so no re-mesh flicker). Height, opacity
     * and colour ease toward their targets. While brewing the target colour runs from the base fluid to the result.
     * Colours: CauldronColors; opacity: LIQUID_ALPHA.
     */
    private void renderLiquid(CauldronBlockEntity cauldron, net.minecraft.world.level.Level level,
            PoseStack pose, MultiBufferSource buffer, int light, float time, CauldronBrewingRecipe recipe) {
        int lvl = cauldron.getBlockState().getValue(CauldronTier0.LEVEL);
        LiquidView view = cauldron.view.liquid;
        if (lvl == 0 && view.alpha < 0.01F) return; // empty and fully faded: nothing to draw or ease

        int rgb = CauldronColors.of(BuiltInRegistries.FLUID.getKey(cauldron.getFluid()));
        float setting = -1; // an item brew's progress: the liquid sinks and clears as it sets into the item
        if (recipe != null) {
            float t = brewFraction(cauldron, recipe, time);
            if (recipe.makesItem()) setting = t;
            int from = CauldronColors.of(recipe.baseFluid());
            int to = CauldronColors.of(recipe.colourFluid());
            rgb = (int) Mth.lerp(t, from >> 16 & 255, to >> 16 & 255) << 16
                    | (int) Mth.lerp(t, from >> 8 & 255, to >> 8 & 255) << 8
                    | (int) Mth.lerp(t, from & 255, to & 255);
        }
        float floor = cauldron.size().surface(0);
        float targetTop = lvl == 0 ? view.top : cauldron.size().surface(lvl) + 0.002F;
        float targetAlpha = lvl == 0 ? 0.0F : LIQUID_ALPHA;
        if (setting >= 0) {
            targetTop = Mth.lerp(setting, targetTop, floor + 0.01F);
            targetAlpha = LIQUID_ALPHA * (1 - setting * setting);
        }
        view.update(time, lvl == 0 && view.top == 0 ? floor : targetTop, targetAlpha, rgb);
        if (view.alpha < 0.01F) return;

        float min = 2.0F / 16.0F, max = 14.0F / 16.0F;
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "block/cauldron/small_cauldron_liquid_mask"));
        VertexConsumer vc = buffer.getBuffer(RenderType.translucent());
        Matrix4f m = pose.last().pose();
        // the 12 px surface shows texels 2 to 14 of the mask, one texel per pixel
        float du = sprite.getU1() - sprite.getU0(), dv = sprite.getV1() - sprite.getV0();
        float u0 = sprite.getU0() + du * 2 / 16, u1 = sprite.getU0() + du * 14 / 16, v0 = sprite.getV0() + dv * 2 / 16, v1 = sprite.getV0() + dv * 14 / 16;
        float[][] corners = {{min, min, u0, v0}, {min, max, u0, v1}, {max, max, u1, v1}, {max, min, u1, v0}};
        for (float[] c : corners) {
            vc.addVertex(m, c[0], view.top, c[1]).setColor((int) view.r, (int) view.g, (int) view.b, (int) (view.alpha * 255))
                    .setUv(c[2], c[3]).setLight(light).setNormal(pose.last(), 0, 1, 0);
        }
    }

    /**
     * The item an item brew makes: while brewing it grows on the cauldron floor (eased out) as the liquid sinks round it; once made it
     * rests there at full size until taken. Drawn with the item's own model, so a block-like item shows as a solid cube.
     */
    private void renderSolid(CauldronBlockEntity cauldron, net.minecraft.world.level.Level level, PoseStack pose, MultiBufferSource buffer,
            int light, float time, CauldronBrewingRecipe recipe) {
        ItemStack shown = cauldron.output();
        float size = SOLID_SIZE;
        if (shown.isEmpty()) {
            if (recipe == null || !recipe.makesItem()) return;
            shown = recipe.result();
            float t = brewFraction(cauldron, recipe, time);
            size = Mth.lerp(1 - (1 - t) * (1 - t), SOLID_START, SOLID_SIZE);
        }
        pose.pushPose();
        pose.translate(0.5F, cauldron.size().surface(0) + size / 2, 0.5F);
        pose.scale(size, size, size);
        itemRenderer.renderStatic(shown, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffer, level, (int) cauldron.getBlockPos().asLong());
        pose.popPose();
    }

    /** The running brew's recipe, looked up on the client from its id; null when unknown. */
    private static CauldronBrewingRecipe activeRecipe(CauldronBlockEntity cauldron, net.minecraft.world.level.Level level) {
        if (cauldron.getActiveRecipeId() == null) return null;
        return level.getRecipeManager().byKey(cauldron.getActiveRecipeId()).map(h -> h.value()).orElse(null) instanceof CauldronBrewingRecipe r ? r : null;
    }

    /** How far the brew is, 0 to 1, by the client's animation clock. */
    private static float brewFraction(CauldronBlockEntity cauldron, CauldronBrewingRecipe recipe, float time) {
        return Mth.clamp((time - cauldron.view.brewAnimStart) / cauldron.brewTicks(recipe), 0.0F, 1.0F);
    }

    /** Smooth pseudo-random value in [-1, 1]: weighted sum of three sines with unrelated speeds. */
    private static float wander(float time, float seed, float f1, float f2, float f3) {
        return 0.5F * Mth.sin(time * f1 + seed) + 0.3F * Mth.sin(time * f2 + seed * 1.9F) + 0.2F * Mth.sin(time * f3 + seed * 3.1F);
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(CauldronBlockEntity be) {
        // items hover one block above the cauldron, outside the block's own bounding box
        var box = new net.minecraft.world.phys.AABB(be.getBlockPos());
        return box.expandTowards(0, 1.5, 0).inflate(1, 0, 1);
    }
}
