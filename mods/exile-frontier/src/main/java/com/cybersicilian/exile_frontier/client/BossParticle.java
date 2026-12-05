package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.ParticleLook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * Draws every boss's own particles ({@link BossParticles}), each as its {@link ParticleLook} says: its sprite by age,
 * at random or flickering, its size and alpha eased over its life, tinted, falling or rising, dragged, spun,
 * crackling, lit or flat on the ground. It flies exactly as it was thrown (an effects keyframe's ring and jet, a
 * server's spread), since the bare constructor adds none of vanilla's random push; only a look's {@code pop} adds
 * one, for what spits.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BossParticle extends TextureSheetParticle {
    /** Vanilla's gravity field is a multiple of this many blocks a tick each tick. */
    private static final float VANILLA_GRAVITY = 0.04F;
    private static final FacingCameraMode FLAT = (rotation, camera, partialTick) -> rotation.rotationX(-Mth.HALF_PI);

    private final ParticleLook look;
    private final SpriteSet sprites;
    private final float size;
    private final float turn;

    private BossParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
            ParticleLook look, SpriteSet sprites) {
        super(level, x, y, z);
        this.look = look;
        this.sprites = sprites;
        this.xd = dx + (random.nextFloat() * 2.0F - 1.0F) * look.popSide();
        this.yd = dy + random.nextFloat() * look.popUp();
        this.zd = dz + (random.nextFloat() * 2.0F - 1.0F) * look.popSide();
        this.lifetime = Math.max(1, look.life(random.nextFloat()));
        this.size = look.size(random.nextFloat());
        this.gravity = look.gravity() / VANILLA_GRAVITY;
        this.friction = look.friction();
        this.hasPhysics = look.collide();
        this.turn = look.spin() * (random.nextBoolean() ? 1.0F : -1.0F);
        this.roll = this.oRoll = random.nextFloat() * Mth.TWO_PI * (look.spin() != 0.0F ? 1.0F : 0.0F);
        if (look.pick() == ParticleLook.Pick.AGE) setSpriteFromAge(sprites);
        else setSprite(sprites.get(random));
        shade();
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        oRoll = roll;
        roll += turn;
        if (look.jitter() > 0.0F) {
            xd += (random.nextFloat() - 0.5F) * look.jitter();
            yd += (random.nextFloat() - 0.5F) * look.jitter();
            zd += (random.nextFloat() - 0.5F) * look.jitter();
        }
        switch (look.pick()) {
            case AGE -> setSpriteFromAge(sprites);
            case FLICKER -> setSprite(sprites.get(random));
            case RANDOM -> { }
        }
        shade();
    }

    /** Size, alpha and tint for where the particle is in its life. */
    private void shade() {
        float t = (float) age / lifetime;
        quadSize = size * look.scale().at(t);
        alpha = Mth.clamp(look.alpha().at(t), 0.0F, 1.0F);
        float[] c = look.tint().at(t);
        setColor(c[0], c[1], c[2]);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public FacingCameraMode getFacingCameraMode() {
        return look.flat() ? FLAT : super.getFacingCameraMode();
    }

    @Override
    protected int getLightColor(float partialTick) {
        return look.glow() ? 0xF000F0 : super.getLightColor(partialTick);
    }

    /** Makes one boss particle of its type's look. */
    private record Provider(SpriteSet sprites, ParticleLook look) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double dx, double dy, double dz) {
            return new BossParticle(level, x, y, z, dx, dy, dz, look, sprites);
        }
    }

    @SubscribeEvent
    public static void providers(RegisterParticleProvidersEvent event) {
        BossParticles.looks().forEach((id, look) -> {
            ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.get(id);
            if (type instanceof SimpleParticleType simple) {
                event.registerSpriteSet(simple, sprites -> new Provider(sprites, look));
            } else {
                ExileFrontier.LOG.error("Boss particles: {} was never registered", id);
            }
        });
    }
}
