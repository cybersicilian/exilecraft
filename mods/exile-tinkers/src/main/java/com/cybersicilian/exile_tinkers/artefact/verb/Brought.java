package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Creatures an Artefact brings in for a while (#2586: the Shrieker Horn's spectre, the Bone Horn's skeletons). One only
 * takes as its target a foe of whoever brought it, goes when its time is up, and leaves no drops and no experience, so
 * an Artefact never farms. Spectralibur's spectres are brought too (#2503). Each carries its time and its owner in its saved data (#2593): loaded again from disk, after a
 * restart or with its chunk, it fights on if its time isn't up and its owner is in the level, and otherwise never comes back.
 */
public final class Brought {
    /** Where a brought mob's saved data keeps who brought it and the game time it goes. */
    static final String TAG = "exile_tinkers:brought";
    private static final Map<Mob, Hatch> BROUGHT = new WeakHashMap<>();

    private record Hatch(LivingEntity owner, long until) {}

    private Brought() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(Brought::onTarget);
        NeoForge.EVENT_BUS.addListener(Brought::onLevelTick);
        NeoForge.EVENT_BUS.addListener(Brought::onDrops);
        NeoForge.EVENT_BUS.addListener(Brought::onExperience);
        NeoForge.EVENT_BUS.addListener(Brought::onJoin);
    }

    /** {@code m} fights for {@code owner} for {@code ticks}, then goes. */
    public static void add(Mob m, LivingEntity owner, int ticks) {
        long until = m.level().getGameTime() + ticks;
        BROUGHT.put(m, new Hatch(owner, until));
        CompoundTag t = new CompoundTag();
        t.putUUID("owner", owner.getUUID());
        t.putLong("until", until);
        m.getPersistentData().put(TAG, t);
    }

    /** Who brought {@code m} in, or null. */
    static LivingEntity owner(Mob m) {
        Hatch h = BROUGHT.get(m);
        return h == null ? null : h.owner();
    }

    /** Whether {@code m}'s saved data says something brought it in. */
    static boolean marked(Mob m) {
        return m.getPersistentData().contains(TAG);
    }

    /**
     * A brought mob loaded again from disk into {@code level}: if its time isn't up and its owner is alive there, it fights
     * for them again; whether it may stay.
     */
    static boolean resume(Mob m, ServerLevel level) {
        CompoundTag t = m.getPersistentData().getCompound(TAG);
        long until = t.getLong("until");
        if (!t.hasUUID("owner") || until <= level.getGameTime()) return false;
        Entity owner = level.getEntity(t.getUUID("owner"));
        if (!(owner instanceof LivingEntity l) || !l.isAlive()) return false;
        BROUGHT.put(m, new Hatch(l, until));
        return true;
    }

    /** A brought mob that comes back from disk either picks up where it was or never enters the level. */
    private static void onJoin(EntityJoinLevelEvent e) {
        if (!e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof Mob m)
                || !marked(m) || BROUGHT.containsKey(m)) return;
        if (!resume(m, level)) e.setCanceled(true);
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
        if (e.getEntity() instanceof Mob m && (BROUGHT.containsKey(m) || marked(m))) e.setCanceled(true);
    }

    private static void onExperience(LivingExperienceDropEvent e) {
        if (e.getEntity() instanceof Mob m && (BROUGHT.containsKey(m) || marked(m))) e.setDroppedExperience(0);
    }
}
