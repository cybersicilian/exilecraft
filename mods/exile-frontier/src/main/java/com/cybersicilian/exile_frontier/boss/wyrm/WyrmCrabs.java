package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.RaisedAdds;
import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The slagback crabs (docs/bosses/17-crucible-wyrm.md § Adds; #3145). From phase two, two climb out of the glass onto
 * the Wyrm's back after each boarding, at most one for each player. Each walks along the back to the nearest unspent
 * bead, raises its claws and clacks for {@link #CLACK} ticks, then clamps on: a clamped bead takes no damage until its
 * crab dies. Until it clamps it pinches riders within reach for 8%, never a shove. When the Wyrm goes under they are
 * washed off.
 *
 * <p>The slagback is the Kiln's own mob ({@code exile_frontier:slagback_crab}); until it has a body the Glassmelt's
 * slagshell stands in, carried along the back from here (its own goals are taken away).
 */
final class WyrmCrabs {
    static final String TAG = "exile_frontier:wyrm_crab";
    static final int PAIR = 2, CLACK = 20, PINCH_EVERY = 40;
    static final float HEALTH = 30.0F, PINCH = 0.27F;
    static final double CRAWL = 0.12, PINCH_REACH = 1.5;

    /** One crab: how far behind the head it is, the bead it is making for, and how long it has clacked there. */
    private static final class Crab {
        double arc;
        int bead, clacked;
        boolean clamped;
    }

    private final CrucibleWyrmEntity wyrm;
    private final RaisedAdds adds;
    private final Map<UUID, Crab> crabs = new HashMap<>();

    WyrmCrabs(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
        this.adds = new RaisedAdds(wyrm, TAG, 8, CrucibleWyrmEntity.PRESENT, () -> RaisedAdds.typeOr(
                "exile_frontier:slagback_crab", RaisedAdds.typeOr("exile_frontier:slagshell", EntityType.SILVERFISH)));
    }

    /** Crabs allowed at once: one a player, eight at most. */
    static int cap(int players) {
        return Math.max(1, Math.min(8, players));
    }

    /** Someone has boarded: from phase two, a pair climbs aboard at the tail. */
    void afterBoarding(ServerLevel level) {
        if (wyrm.phase() < 2) return;
        int room = cap(wyrm.players(CrucibleWyrmEntity.PRESENT).size()) - adds.standing(level).size();
        for (int i = 0; i < Math.min(PAIR, room); i++) {
            double arc = CrucibleWyrmEntity.BODY - 2.0 - 3.0 * i;
            Mob crab = adds.raise(level, onBack(arc), 0);
            if (crab == null) return;
            ready(crab);
            Crab state = new Crab();
            state.arc = arc;
            state.bead = -1;
            crabs.put(crab.getUUID(), state);
        }
    }

    private static void ready(Mob crab) {
        crab.goalSelector.removeAllGoals(g -> true);
        crab.targetSelector.removeAllGoals(g -> true);
        crab.setTarget(null);
        crab.setNoGravity(true);
        AttributeInstance health = crab.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(HEALTH);
        crab.setHealth(HEALTH);
        CompoundTag tag = new CompoundTag();
        crab.addAdditionalSaveData(tag);
        tag.putString("DeathLootTable", "minecraft:empty");
        crab.readAdditionalSaveData(tag);
    }

    private Vec3 onBack(double arc) {
        Vec3 at = wyrm.spine().at(arc);
        return new Vec3(at.x, wyrm.getY() + CrucibleWyrmEntity.BACK, at.z);
    }

    /** Whether a crab is clamped on the bead whose shell is {@code zone}. */
    boolean clamps(String zone) {
        for (Crab c : crabs.values()) {
            if (c.clamped && c.bead > 0 && WyrmRig.shell(c.bead).equals(zone)) return true;
        }
        return false;
    }

    /** The unspent, unclamped bead nearest {@code arc}, 1 to 18, or -1. */
    private int beadNear(double arc, Crab self) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 1; i <= WyrmRig.BEADS; i++) {
            if (wyrm.parts().broken(WyrmRig.shell(i))) continue;
            boolean taken = false;
            for (Crab c : crabs.values()) taken |= c != self && c.bead == i;
            double d = Math.abs(WyrmRig.arcOfBead(i) - arc);
            if (!taken && d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    void tick(ServerLevel level) {
        if (crabs.isEmpty()) return;
        if (!wyrm.ride().ridden() && !wyrm.ride().boardable()) { // its back is under: they are washed off
            clear(level);
            return;
        }
        crabs.keySet().removeIf(id -> !(level.getEntity(id) instanceof Mob m) || !m.isAlive());
        for (Mob crab : adds.standing(level)) {
            Crab state = crabs.get(crab.getUUID());
            if (state == null) continue;
            if (state.bead < 0 || wyrm.parts().broken(WyrmRig.shell(state.bead))) {
                state.bead = beadNear(state.arc, state);
                state.clacked = 0;
                state.clamped = false;
            }
            if (state.bead > 0) {
                double to = WyrmRig.arcOfBead(state.bead), gap = to - state.arc;
                if (Math.abs(gap) > CRAWL) {
                    state.arc += Math.signum(gap) * CRAWL;
                } else if (!state.clamped) {
                    if (state.clacked == 0) WyrmRig.sound(level, crab.position(), WyrmRig.S_CLACK, 2.0F, 1.0F);
                    if (++state.clacked >= CLACK) state.clamped = true;
                }
            }
            Vec3 at = onBack(state.arc);
            crab.setPos(at.x, at.y, at.z);
            crab.setDeltaMovement(Vec3.ZERO);
            if (state.clamped || wyrm.tickCount % PINCH_EVERY != 0) continue;
            for (Player p : wyrm.ride().riders(level)) {
                if (p.distanceTo(crab) <= PINCH_REACH) wyrm.strike(p, Blow.PINCH, PINCH, 0.0);
            }
        }
    }

    void clear(ServerLevel level) {
        adds.clear(level);
        crabs.clear();
    }
}
