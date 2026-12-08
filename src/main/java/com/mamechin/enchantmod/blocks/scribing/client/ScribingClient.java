package com.mamechin.enchantmod.blocks.scribing.client;

import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.registry.ModBlockEntities;
import com.mamechin.enchantmod.registry.ModMenus;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** The scribing table's client wiring: its screen, the renderer for its books, and the book model's layer. */
@EventBusSubscriber(modid = EnchantMod.MODID, value = Dist.CLIENT)
public final class ScribingClient {
    private ScribingClient() {}

    @SubscribeEvent
    static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.SCRIBING_TABLE.get(), ScribingTableScreen::new);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.SCRIBING_TABLE.get(), ScribingTableRenderer::new);
    }

    @SubscribeEvent
    static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ScribingBookModel.LAYER, ScribingBookModel::createLayer);
    }
}
