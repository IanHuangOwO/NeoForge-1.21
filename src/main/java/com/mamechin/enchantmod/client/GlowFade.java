package com.mamechin.enchantmod.client;

import com.mamechin.enchantmod.EnchantMod;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Glow layers that fade in and out (author, 2026-12-06: they used to switch on and off). A glow model is drawn at full brightness and
 * see-through, its opacity following the spin: none at rest, rising through the warm-up, full while enchanting, falling through the
 * cool-down. Drawn translucent without back-face culling, like the sphere's cutout. Glow draws are collected while a renderer draws its
 * solid parts and written at the end ({@link #flush}): taking another buffer from the source in between ends the one being filled.
 */
public final class GlowFade {
    private static final RenderType GLOW = RenderType.create(EnchantMod.MODID + ":glow_fade", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS,
            RenderType.SMALL_BUFFER_SIZE, true, true, RenderType.CompositeState.builder().setLightmapState(RenderStateShard.LIGHTMAP)
                    .setShaderState(RenderStateShard.RENDERTYPE_TRANSLUCENT_SHADER).setTextureState(RenderStateShard.BLOCK_SHEET_MIPPED)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY).setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE).createCompositeState(true));
    private static final Direction[] SIDES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private record Draw(PoseStack.Pose pose, ModelResourceLocation model) {}

    private final List<Draw> draws = new ArrayList<>();

    /** Below this the glow is not drawn at all. */
    private static final float MIN = 0.01F;

    /** Remembers {@code model} at the pose's current transform, to draw at {@link #flush}. */
    public void add(PoseStack pose, ModelResourceLocation model) {
        draws.add(new Draw(pose.last().copy(), model));
    }

    /** Draws every collected glow at {@code strength} (0 to 1) and forgets them. */
    public void flush(MultiBufferSource buffer, float strength) {
        if (strength > MIN && !draws.isEmpty()) {
            VertexConsumer consumer = buffer.getBuffer(GLOW);
            var models = Minecraft.getInstance().getModelManager();
            RandomSource random = RandomSource.create(42);
            float alpha = Math.min(1, strength);
            for (Draw d : draws) {
                var model = models.getModel(d.model());
                for (Direction side : SIDES) {
                    random.setSeed(42);
                    for (BakedQuad quad : model.getQuads(null, side, random, ModelData.EMPTY, null)) {
                        consumer.putBulkData(d.pose(), quad, 1, 1, 1, alpha, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, false);
                    }
                }
            }
        }
        draws.clear();
    }
}
