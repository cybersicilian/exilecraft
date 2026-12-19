package com.cybersicilian.exile_core.trinket;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile.rules.gadget.Trinkets.Verb;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Tracker's Nosegay ({@link Pieces}): fresh tracks show to its wearer, and to nobody else. Once a second the nose
 * notes where each creature within reach stands; a creature that has moved leaves a trail of its last few places,
 * drawn for the wearer alone as motes low on the ground (green for a beast, red for a foe). A creature out of reach
 * loses its trail.
 */
public final class Scent {
    /** The trails one wearer follows: each creature's last places, oldest first. */
    private static final Map<UUID, Map<Integer, Deque<Vec3>>> TRAILS = new HashMap<>();

    private Scent() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(Scent::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> TRAILS.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> TRAILS.remove(e.getEntity().getUUID()));
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || (p.tickCount + p.getId()) % Trinkets.SCENT_EVERY != 0) return;
        if (!Pieces.wears(p, Verb.SCENT)) {
            if (!TRAILS.isEmpty()) TRAILS.remove(p.getUUID());
            return;
        }
        sniff(p);
    }

    /** One sniff: note where the creatures near {@code p} stand and show their trails. The motes shown. */
    public static int sniff(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Map<Integer, Deque<Vec3>> trails = TRAILS.computeIfAbsent(p.getUUID(), id -> new HashMap<>());
        Map<Integer, Mob> near = new HashMap<>();
        for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(Trinkets.SCENT_RANGE), Mob::isAlive)) {
            near.put(m.getId(), m);
        }
        int shown = 0;
        for (Iterator<Map.Entry<Integer, Deque<Vec3>>> it = trails.entrySet().iterator(); it.hasNext();) {
            if (!near.containsKey(it.next().getKey())) it.remove();
        }
        for (Mob m : near.values()) {
            Deque<Vec3> trail = trails.computeIfAbsent(m.getId(), id -> new ArrayDeque<>());
            Vec3 here = m.position();
            if (trail.isEmpty() || trail.peekLast().distanceToSqr(here) > 1) {
                trail.addLast(here);
                if (trail.size() > Trinkets.SCENT_STEPS) trail.removeFirst();
            }
            ParticleOptions mote = m instanceof Enemy ? ParticleTypes.CRIMSON_SPORE : ParticleTypes.COMPOSTER;
            for (Vec3 step : trail) {
                if (step == trail.peekLast()) continue;   // where it stands now is no track
                level.sendParticles(p, mote, true, step.x, step.y + 0.15, step.z, 2, 0.1, 0.02, 0.1, 0);
                shown++;
            }
        }
        return shown;
    }
}
