package com.cybersicilian.exile_wilderness.client.stream;

import java.util.Optional;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleGroup;

/**
 * A droplet of spray thrown up where water falls, or over a fall's lip: it arcs under gravity and is gone once it
 * drops back past where it was thrown from. It never collides or reads the world.
 */
final class SprayParticle extends TextureSheetParticle {
    /** How far below where it was thrown from it may fall before it is gone. */
    private static final double DROP = 0.15;

    private final ParticleGroup cap;
    private final double floor;
    private final float opacity;

    SprayParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, ParticleGroup cap) {
        super(level, x, y, z);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.cap = cap;
        hasPhysics = false;
        gravity = 0.9F;
        friction = 0.96F;
        lifetime = 8 + random.nextInt(9);
        quadSize = 0.035F + random.nextFloat() * 0.025F;
        floor = y - DROP;
        opacity = 0.8F + random.nextFloat() * 0.2F;
        alpha = opacity;
        pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (y < floor) {
            remove();
        }
        alpha = opacity * Math.min(1F, (lifetime - age) / 4F);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public Optional<ParticleGroup> getParticleGroup() {
        return Optional.of(cap);
    }
}
