package com.cybersicilian.exile_wilderness.particle;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Exile Wilderness's particles: the life on running water (client/stream). Each is a plain type whose speed is the
 * velocity it is spawned with; how it looks and moves is its client provider's (StreamParticles).
 */
public final class WildParticles {
    public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, ExileWilderness.MODID);

    /** Foam lying on a pool where water falls into it, spreading and breaking up as it rides away. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STREAM_FOAM = simple("stream_foam");
    /** A droplet thrown up where water falls, or over the lip of a fall. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STREAM_SPRAY = simple("stream_spray");
    /** A bubble or fleck of froth riding running water's surface. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STREAM_BUBBLE = simple("stream_bubble");
    /** A leaf afloat, carried down the current; tinted by the foliage where it lands. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STREAM_LEAF = simple("stream_leaf");
    /** A twig afloat, carried down the current. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STREAM_TWIG = simple("stream_twig");

    private WildParticles() {
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> simple(String name) {
        return TYPES.register(name, () -> new SimpleParticleType(false));
    }
}
