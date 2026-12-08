package com.mamechin.enchantmod.items.dust.client;

import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.registry.ModParticles;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The lapis dust rites' client wiring: the dust grain particle. */
@EventBusSubscriber(modid = EnchantMod.MODID, value = Dist.CLIENT)
public final class DustClient {
    private DustClient() {}

    @SubscribeEvent
    static void onRegisterParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.LAPIS_SPRINKLE.get(), LapisSprinkleParticle.Provider::new);
    }
}
