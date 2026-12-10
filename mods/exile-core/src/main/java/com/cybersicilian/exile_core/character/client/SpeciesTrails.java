package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile_core.character.Characters;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * What a species gives off as it goes (#1744): its form's {@code trail} (Smokeborn: wisps of smoke), drawn by every
 * client near it, rising off the shoulders and head. Not off one's own body in first person, where it would fog the view.
 */
final class SpeciesTrails {
    /** About one wisp in so many ticks. */
    private static final int EVERY = 5;
    /** How near, squared, a body must be for its wisps to be drawn. */
    private static final double NEAR = 48 * 48;
    private static final Map<String, Optional<SimpleParticleType>> TYPES = new HashMap<>();

    private SpeciesTrails() {}

    static void init() { NeoForge.EVENT_BUS.addListener(SpeciesTrails::tick); }

    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.isInvisible() || p.isSpectator() || !p.hasData(Characters.DATA.get())) continue;
            if ((p == mc.player && mc.options.getCameraType().isFirstPerson()) || p.distanceToSqr(mc.player) > NEAR) continue;
            String trail = LookKitLoader.current().form(p.getData(Characters.DATA).species()).trail();
            RandomSource r = p.getRandom();
            if (trail.isEmpty() || r.nextInt(EVERY) != 0) continue;
            type(trail).ifPresent(t -> mc.level.addParticle(t, p.getX() + (r.nextDouble() - 0.5) * p.getBbWidth(),
                    p.getY() + p.getBbHeight() * (0.55 + 0.45 * r.nextDouble()),
                    p.getZ() + (r.nextDouble() - 0.5) * p.getBbWidth(), 0, 0.015, 0));
        }
    }

    /** A plain particle by id; empty for one that needs options or isn't registered. */
    private static Optional<SimpleParticleType> type(String id) {
        return TYPES.computeIfAbsent(id, k -> {
            ResourceLocation rl = ResourceLocation.tryParse(k);
            return rl != null && BuiltInRegistries.PARTICLE_TYPE.get(rl) instanceof SimpleParticleType t ? Optional.of(t) : Optional.empty();
        });
    }
}
