package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.RaisedAdds;
import com.cybersicilian.exile_frontier.boss.TimeStop;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * The Winders (docs/bosses/16-escapement.md § Adds; #3144): clockwork beetles with a winding key on the back. In phase
 * two, a pair climbs out of the ring seams after every second lock. Each runs to the clock, clings to a leg and turns
 * its key: every {@link #WIND} ticks it clings, the clock heals {@link #HEAL} of its health. One good hit kills one,
 * and a lock stops them like everything else ({@link TimeStop}). At most 2, 4 or 6 stand for one, four or eight
 * players; in a fight they drop nothing. None come in phase three: the seams fell with the outer ring.
 *
 * <p>The Winder is the Gearward's own mob, {@code exile_frontier:winder}; until it has a body the Stillwork's brass
 * drone stands in for it, driven from here (its own goals are taken away).
 */
final class EscapementWinders {
    static final String TAG = "exile_frontier:escapement_winder";
    static final int WIND = 60, PAIR = 2, EVERY_LOCKS = 2;
    static final float HEAL = 0.015F, HEALTH = 8.0F;
    static final double RUN = 0.25, CLING = 3.5;

    private final EscapementEntity clock;
    private final RaisedAdds adds;
    private final Map<UUID, Integer> wound = new HashMap<>();
    private int locks;

    EscapementWinders(EscapementEntity clock) {
        this.clock = clock;
        this.adds = new RaisedAdds(clock, TAG, 6, EscapementEntity.PRESENT, () -> RaisedAdds.typeOr(
                "exile_frontier:winder", RaisedAdds.typeOr("exile_frontier:brass_drone", EntityType.SILVERFISH)));
    }

    /** Winders allowed at once: 2, 4, 6 for one, four, eight players. */
    static int cap(int players) {
        return Math.min(6, 2 + 2 * ((Math.max(1, players) - 1) / 3));
    }

    /** A lock of phase two has let go: after every second one, a pair climbs out of the seams. */
    void afterLock(ServerLevel level) {
        if (clock.phase() != 2 || ++locks % EVERY_LOCKS != 0) return;
        int room = cap(clock.players(EscapementEntity.LEASH).size()) - adds.standing(level).size();
        Vec3 centre = clock.home();
        for (int i = 0; i < Math.min(PAIR, room); i++) {
            double seam = i == 0 ? GreatDial.INNER : GreatDial.MIDDLE;
            Vec3 at = centre.add(GreatDial.along(clock.getRandom().nextDouble() * Math.PI * 2.0).scale(seam));
            Mob winder = adds.raise(level, at, 0);
            if (winder == null) return;
            ready(winder);
            EscapementRig.sound(level, at, EscapementRig.S_WINDER_SKITTER, 2.0F, 1.0F);
        }
    }

    /** A raised mob made a Winder: no will of its own, one hit's worth of health, the plan's run, nothing to drop. */
    private static void ready(Mob winder) {
        winder.goalSelector.removeAllGoals(g -> true);
        winder.targetSelector.removeAllGoals(g -> true);
        winder.setTarget(null);
        AttributeInstance health = winder.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(HEALTH);
        winder.setHealth(HEALTH);
        AttributeInstance speed = winder.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(RUN);
        CompoundTag tag = new CompoundTag();
        winder.addAdditionalSaveData(tag);
        tag.putString("DeathLootTable", "minecraft:empty");
        winder.readAdditionalSaveData(tag);
    }

    /** Server, every tick: each Winder runs to the clock, and winds it while it clings. */
    void tick(ServerLevel level) {
        for (Mob winder : adds.standing(level)) {
            if (TimeStop.stopped(winder)) continue;
            winder.setTarget(null);
            if (winder.distanceTo(clock) > CLING) {
                wound.remove(winder.getUUID());
                if (clock.tickCount % 10 == 0) winder.getNavigation().moveTo(clock, 1.0);
                continue;
            }
            winder.getNavigation().stop();
            if (wound.merge(winder.getUUID(), 1, Integer::sum) % WIND != 0) continue;
            clock.heal(clock.getMaxHealth() * HEAL);
            EscapementRig.sound(level, winder.position(), EscapementRig.S_WINDER_WIND, 1.5F, 1.0F);
            level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), winder.getX(), winder.getY() + 0.6, winder.getZ(),
                    8, 0.2, 0.2, 0.2, 0.05);
        }
        if (clock.tickCount % 100 == 0) wound.keySet().removeIf(id -> level.getEntity(id) == null);
    }

    int standing(ServerLevel level) {
        return adds.standing(level).size();
    }

    void clear(ServerLevel level) {
        adds.clear(level);
        wound.clear();
    }
}
