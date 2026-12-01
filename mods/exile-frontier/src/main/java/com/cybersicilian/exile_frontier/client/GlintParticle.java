package com.cybersicilian.exile_frontier.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A twinkle of light in the Scintillant Sands: it swells and fades as it drifts, always at full brightness. */
public final class GlintParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float size;

    private GlintParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz);
        this.sprites = sprites;
        this.xd = dx + (random.nextDouble() - 0.5) * 0.01;
        this.yd = dy + random.nextDouble() * 0.01;
        this.zd = dz + (random.nextDouble() - 0.5) * 0.01;
        this.friction = 0.94F;
        this.hasPhysics = false;
        this.lifetime = 20 + random.nextInt(30);
        this.size = 0.06F + random.nextFloat() * 0.06F;
        this.quadSize = 0;
        float tint = random.nextFloat();
        setColor(0.85F + 0.15F * tint, 0.75F + 0.2F * (1 - tint), 1.0F); // rose to lilac
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        setSpriteFromAge(sprites);
        float t = (float) age / lifetime;
        quadSize = size * Mth.sin(t * Mth.PI);
        alpha = 1.0F - t * t;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new GlintParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
