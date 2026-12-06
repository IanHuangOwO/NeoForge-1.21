package com.mamechin.enchantmod.multiblock.sphere.client;

import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.registry.ModBlockEntities;
import com.mamechin.enchantmod.multiblock.sphere.SphereCoreBlock;
import com.mamechin.enchantmod.multiblock.sphere.SphereCoreBlockEntity;
import com.mamechin.enchantmod.registry.ModMenus;
import com.mamechin.enchantmod.registry.ModTags;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** The Armillary sphere's client wiring: its renderer, models, tree slot screen, and the tier readout beside the crosshair. */
@EventBusSubscriber(modid = EnchantMod.MODID, value = Dist.CLIENT)
public final class SphereClient {
    private SphereClient() {}

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.SPHERE_CORE.get(), SphereRenderer::new);
    }

    @SubscribeEvent
    static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        SphereRenderer.MODELS.forEach(event::register);
    }

    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.SPHERE.get(), SphereScreen::new);
    }

    /** Holding a quill and pointing at a formed sphere (core or part) shows its tier and the enchant power of the shelves it linked. */
    @SubscribeEvent
    static void onRenderSphereInfo(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.options.hideGui || mc.level == null || mc.player == null || !(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!mc.player.getMainHandItem().is(ModTags.QUILLS) && !mc.player.getOffhandItem().is(ModTags.QUILLS)) return;
        BlockPos core = SphereCoreBlock.coreAt(mc.level, hit.getBlockPos());
        if (core == null || !(mc.level.getBlockEntity(core) instanceof SphereCoreBlockEntity sphere)) return;
        GuiGraphics graphics = event.getGuiGraphics();
        int x = graphics.guiWidth() / 2 + 8, y = graphics.guiHeight() / 2 + 6;
        graphics.drawString(mc.font, Component.translatable("gui.enchantmod.altar.tier", sphere.tier()), x, y, 0xFFE0C070);
        if (sphere.shelves().isEmpty()) graphics.drawString(mc.font, Component.translatable("gui.enchantmod.sphere.not_scanned"), x, y + 10, 0xFFE0C070);
        else graphics.drawString(mc.font, Component.translatable("gui.enchantmod.altar.power", com.mamechin.enchantmod.blocks.shelf.CreativeShelfBlockEntity.display(sphere.power())), x, y + 10, 0xFFE0C070);
    }
}
