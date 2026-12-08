package com.mamechin.enchantmod.registry;

import com.mamechin.enchantmod.EnchantMod;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, EnchantMod.MODID);

    /**
     * An enchant glyph drained from a book. Spawned like the vanilla enchant particle: position = where it lands, speed = the offset
     * back to where it starts; it wanders on the way ({@link GlyphPath}).
     */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> DRAIN_GLYPH = PARTICLE_TYPES.register("drain_glyph", () -> new SimpleParticleType(false));

    /** A grain of lapis dust sprinkled into a cauldron. Spawned with its starting speed as the speed arguments. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LAPIS_SPRINKLE = PARTICLE_TYPES.register("lapis_sprinkle", () -> new SimpleParticleType(false));

    private ModParticles() {}
}
