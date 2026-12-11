package com.cybersicilian.terramity.client;

import com.cybersicilian.terramity.registry.PortParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** Every {@link PortParticles.Kind}, drawn from its row of numbers: glints flick through their frames, smoke swells and fades. */
final class PortParticle extends TextureSheetParticle {
    private final PortParticles.Kind kind;
    private final SpriteSet sprites;

    private PortParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz,
                         PortParticles.Kind kind, SpriteSet sprites) {
        super(level, x, y, z);
        this.kind = kind;
        this.sprites = sprites;
        this.lifetime = kind.lifetime;
        this.gravity = kind.gravity;
        this.hasPhysics = false;
        this.xd = vx * kind.speed;
        this.yd = vy * kind.speed;
        this.zd = vz * kind.speed;
        this.quadSize *= kind.size;
        if (kind.smoke) setSprite(sprites.get(0, 1));
        else pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (kind.smoke) {
            quadSize = 0.1F * (age * 0.33F + kind.size);
            int fadeFrom = Math.max(0, lifetime - 60);
            if (age > fadeFrom) alpha = 1F - (age - fadeFrom) / (float) (lifetime - fadeFrom);
        } else if (kind == PortParticles.Kind.laser) {
            setSprite(sprites.get((age / 2) % 6, 5));
        }
    }

    @Override
    protected int getLightColor(float partialTick) {
        return kind.bright ? 0xF000F0 : super.getLightColor(partialTick);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    static void register(RegisterParticleProvidersEvent event) {
        for (PortParticles.Kind kind : PortParticles.Kind.values()) {
            event.registerSpriteSet(kind.type(), sprites -> (ParticleProvider<SimpleParticleType>)
                    (type, level, x, y, z, vx, vy, vz) -> new PortParticle(level, x, y, z, vx, vy, vz, kind, sprites));
        }
    }
}
