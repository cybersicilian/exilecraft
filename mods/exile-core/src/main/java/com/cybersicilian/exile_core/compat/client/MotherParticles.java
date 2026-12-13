package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.vampirism.MotherFight;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * The Mother's own particles (#3161, #2061: no vanilla stand-ins). {@code exile_core:mother/pulse} is a red sap mote
 * that climbs slowly and glows; {@code exile_core:mother/lash} is soil and root splinters, thrown up and falling back.
 * Their sprites are {@code textures/particle/mother/}, written by {@code tools/textures/mother_particles.py}.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class MotherParticles {
    private MotherParticles() {}

    @SubscribeEvent
    public static void providers(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(MotherFight.PULSE.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Mote(level, x, y, z, dx, dy, dz, sprites, true));
        event.registerSpriteSet(MotherFight.LASH.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Mote(level, x, y, z, dx, dy, dz, sprites, false));
    }

    private static final class Mote extends TextureSheetParticle {
        private final SpriteSet sprites;
        private final boolean sap;

        Mote(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, boolean sap) {
            super(level, x, y, z, dx, dy, dz);
            this.sprites = sprites;
            this.sap = sap;
            // The base class scatters a new particle; keep only what the sender asked for.
            xd = dx;
            zd = dz;
            yd = sap ? dy + 0.02 : dy + 0.12 + random.nextDouble() * 0.1;
            gravity = sap ? -0.02F : 0.7F;
            friction = sap ? 0.92F : 0.96F;
            lifetime = sap ? 18 + random.nextInt(11) : 14 + random.nextInt(9);
            quadSize = sap ? 0.09F + random.nextFloat() * 0.05F : 0.07F + random.nextFloat() * 0.06F;
            hasPhysics = !sap;
            setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (!removed) setSpriteFromAge(sprites);
            if (age > lifetime * 3 / 4) alpha = Math.max(0.0F, 1.0F - (age - lifetime * 0.75F) / (lifetime * 0.25F));
        }

        @Override
        protected int getLightColor(float partialTick) {
            return sap ? 0xF000F0 : super.getLightColor(partialTick); // the sap glows; the soil is lit by the cave
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }
    }
}
