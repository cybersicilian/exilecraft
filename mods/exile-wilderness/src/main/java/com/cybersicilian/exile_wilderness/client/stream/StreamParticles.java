package com.cybersicilian.exile_wilderness.client.stream;

import com.cybersicilian.exile_wilderness.client.stream.FloatingParticle.Kind;
import com.cybersicilian.exile_wilderness.particle.WildParticles;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleGroup;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * Running water's particles on the client: how each floating kind behaves, the caps on how many of each may exist at
 * once (vanilla's ParticleGroup: the engine turns away any past its cap), and their providers.
 */
public final class StreamParticles {
    /** Foam: a puff that spreads, breaks up through its four frames and rides a few blocks down before it is gone. */
    static final Kind FOAM = new Kind(30, 60, 0.13F, 1.4F, 0.02F, 0.06F, 0.9F, true, new ParticleGroup(64));
    /** A bubble or a fleck of froth: small and quick, a few blocks down the current. */
    static final Kind BUBBLE = new Kind(25, 50, 0.045F, 0F, 0F, 0.1F, 0.85F, false, new ParticleGroup(96));
    private static final ParticleGroup DEBRIS = new ParticleGroup(24);
    /** A leaf or a twig: slow to turn, carried for ten to eighteen seconds, twenty to thirty blocks. */
    static final Kind LEAF = new Kind(200, 360, 0.1F, 0F, 0.03F, 0.09F, 1F, false, DEBRIS);
    static final Kind TWIG = new Kind(200, 360, 0.11F, 0F, 0.015F, 0.09F, 1F, false, DEBRIS);
    private static final ParticleGroup SPRAY = new ParticleGroup(64);
    /** A quarter of the leaves are withered: straw, tan and brown rather than the foliage's green. */
    private static final int[] WITHERED = {0xC8A050, 0xB07838, 0x8E6436};

    private StreamParticles() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        floating(event, WildParticles.STREAM_FOAM.get(), FOAM);
        floating(event, WildParticles.STREAM_BUBBLE.get(), BUBBLE);
        floating(event, WildParticles.STREAM_TWIG.get(), TWIG);
        event.registerSpriteSet(WildParticles.STREAM_LEAF.get(), sprites -> (type, level, x, y, z, xd, yd, zd) -> {
            FloatingParticle leaf = new FloatingParticle(level, x, y, z, xd, zd, sprites, LEAF);
            leaf.tint(leafColour(level, x, y, z));
            return leaf.afloat() ? leaf : null;
        });
        event.registerSpriteSet(WildParticles.STREAM_SPRAY.get(),
                sprites -> (type, level, x, y, z, xd, yd, zd) -> new SprayParticle(level, x, y, z, xd, yd, zd, sprites, SPRAY));
    }

    private static void floating(RegisterParticleProvidersEvent event, SimpleParticleType type, Kind kind) {
        event.registerSpriteSet(type, sprites -> provider(sprites, kind));
    }

    private static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites, Kind kind) {
        return (type, level, x, y, z, xd, yd, zd) -> {
            FloatingParticle particle = new FloatingParticle(level, x, y, z, xd, zd, sprites, kind);
            return particle.afloat() ? particle : null;
        };
    }

    private static int leafColour(ClientLevel level, double x, double y, double z) {
        RandomSource random = level.getRandom();
        return random.nextInt(4) == 0 ? WITHERED[random.nextInt(WITHERED.length)]
                : BiomeColors.getAverageFoliageColor(level, BlockPos.containing(x, y, z));
    }
}
