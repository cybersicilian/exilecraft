package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Creatures an Artefact brings in for a while (#2586: the Shrieker Horn's spectre, the Bone Horn's skeletons). One only
 * takes as its target a foe of whoever brought it, goes when its time is up, and leaves no drops and no experience, so
 * an Artefact never farms.
 */
final class Brought {
    private static final Map<Mob, Hatch> BROUGHT = new WeakHashMap<>();

    private record Hatch(LivingEntity owner, long until) {}

    private Brought() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Brought::onTarget);
        NeoForge.EVENT_BUS.addListener(Brought::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Brought::onDrops);
        NeoForge.EVENT_BUS.addListener(Brought::onExperience);
    }

    /** {@code m} fights for {@code owner} for {@code ticks}, then goes. */
    static void add(Mob m, LivingEntity owner, int ticks) {
        BROUGHT.put(m, new Hatch(owner, m.level().getGameTime() + ticks));
    }

    /** Who brought {@code m} in, or null. */
    static LivingEntity owner(Mob m) {
        Hatch h = BROUGHT.get(m);
        return h == null ? null : h.owner();
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity next = e.getNewAboutToBeSetTarget();
        Hatch h = e.getEntity() instanceof Mob m ? BROUGHT.get(m) : null;
        if (h != null && next != null && !ArtefactVerbs.foe(next, h.owner())) e.setCanceled(true);
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0 || BROUGHT.isEmpty()) return;
        long now = level.getGameTime();
        Iterator<Map.Entry<Mob, Hatch>> it = BROUGHT.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Mob, Hatch> h = it.next();
            if (h.getKey().level() != level) continue;
            if (!h.getKey().isAlive() || h.getValue().until() <= now || !h.getValue().owner().isAlive()) {
                it.remove();
                if (h.getKey().isAlive()) h.getKey().discard();
            }
        }
    }

    private static void onDrops(LivingDropsEvent e) {
        if (e.getEntity() instanceof Mob m && BROUGHT.containsKey(m)) e.setCanceled(true);
    }

    private static void onExperience(LivingExperienceDropEvent e) {
        if (e.getEntity() instanceof Mob m && BROUGHT.containsKey(m)) e.setDroppedExperience(0);
    }
}
