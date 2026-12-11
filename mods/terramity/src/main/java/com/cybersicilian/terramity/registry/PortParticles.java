package com.cybersicilian.terramity.registry;

import com.cybersicilian.terramity.Terramity;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Terramity's particles the kept bosses throw, each one row of numbers read from upstream's particle classes
 * (specs/sniffers.md §7). One client class draws them all ({@code client/PortParticle}); the sprite lists are
 * upstream's {@code particles/<id>.json}, kept through tools/keep.json.
 */
public final class PortParticles {
    /**
     * @param lifetime ticks
     * @param size     quad size multiplier (smoke: the starting size, growing a third a tick)
     * @param gravity  negative rises
     * @param speed    multiplier on the spawn velocity
     * @param bright   full-bright
     * @param smoke    translucent, swelling and fading over its last 60 ticks; otherwise animated through its frames
     */
    public enum Kind {
        shiny_glint(16, 3F, -0.9F, 1F, true, false),
        bomb_smoke(64, 6F, 0.12F, 0.05F, false, true),
        bomb_smoke_dark(64, 6F, -0.12F, 0.05F, false, true),
        holy_glint(16, 3F, 0F, 1F, true, false),
        ultra_glint(16, 3F, -0.9F, 1F, true, false),
        ultra_glint_no_gravity(16, 3F, 0F, 1F, true, false),
        kamehameha_particle(16, 1.2F, 0F, 1F, true, false),
        galick_gun_particle(16, 1.2F, 0F, 1F, true, false),
        blue_energy_smoke(64, 6F, -0.12F, 0.05F, true, true),
        purple_energy_smoke(64, 6F, -0.12F, 0.05F, true, true),
        laser(12, 5F, 0F, 1F, true, false),
        // The Trial Spire's (S5). The specs give no numbers for these three: short, full-bright, weightless.
        stygian_particle(20, 1F, 0F, 1F, true, false),
        soul_laser(10, 2F, 0F, 1F, true, false),
        electric_shock_particle(8, 1F, 0F, 1F, true, false);

        public final int lifetime;
        public final float size, gravity, speed;
        public final boolean bright, smoke;

        Kind(int lifetime, float size, float gravity, float speed, boolean bright, boolean smoke) {
            this.lifetime = lifetime;
            this.size = size;
            this.gravity = gravity;
            this.speed = speed;
            this.bright = bright;
            this.smoke = smoke;
        }

        public SimpleParticleType type() {
            return TYPES.get(this).get();
        }
    }

    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Terramity.MOD_ID);
    private static final Map<Kind, DeferredHolder<ParticleType<?>, SimpleParticleType>> TYPES = new EnumMap<>(Kind.class);

    static {
        for (Kind kind : Kind.values()) {
            TYPES.put(kind, PARTICLES.register(kind.name(), () -> new SimpleParticleType(kind.bright)));
        }
    }

    private PortParticles() {}

    public static void register(IEventBus modBus) {
        PARTICLES.register(modBus);
    }
}
