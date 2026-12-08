package com.mamechin.enchantmod.items.dust.client;

import com.mamechin.enchantmod.items.dust.DustRites;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * One tiny grain of lapis dust thrown from the player's hand in a lapis dust rite ({@link DustRites}). It flies with the speed it was
 * given, falls under {@link DustRites#SPRINKLE_GRAVITY} with no air drag (so the server's aim is exact), stops where it lands, on a floor or
 * stuck to a wall it hits, and fades there.
 */
public class LapisSprinkleParticle extends TextureSheetParticle {
    private int landedAt = -1;

    protected LapisSprinkleParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        xd = dx;
        yd = dy;
        zd = dz;
        friction = 1.0F;
        gravity = (float) (DustRites.SPRINKLE_GRAVITY / 0.04);
        hasPhysics = true;
        lifetime = 40 + random.nextInt(10);
        quadSize = 0.05F + random.nextFloat() * 0.04F;
        float shade = 0.75F + random.nextFloat() * 0.25F;
        boolean glint = random.nextInt(5) == 0; // a few lighter grains catch the light
        rCol = (glint ? 0.45F : 0.13F) * shade;
        gCol = (glint ? 0.65F : 0.30F) * shade;
        bCol = (glint ? 1.00F : 0.80F) * shade;
    }

    @Override
    public void tick() {
        boolean movingX = xd != 0, movingZ = zd != 0;
        super.tick();
        // a particle's move zeroes the speed it was stopped on: a floor, or a wall it hit side-on
        boolean hitWall = (movingX && xd == 0) || (movingZ && zd == 0);
        if ((onGround || hitWall) && landedAt < 0) landedAt = age;
        if (landedAt >= 0) {
            xd = yd = zd = 0;
            alpha = Math.max(0, 1.0F - (age - landedAt) / 15.0F);
            if (alpha == 0) remove();
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            LapisSprinkleParticle particle = new LapisSprinkleParticle(level, x, y, z, dx, dy, dz);
            particle.pickSprite(sprites);
            return particle;
        }
    }
}
