package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_frontier.boss.BossDamage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What burns on Kaplan's floor (docs/bosses/23-kaplan.md, Attacks; #1942): patches of live coal and smoke, each drawn
 * plainly for as long as it lasts. A landed Coal Lob and a thrown cage's coals (100 ticks), a stoker's spilled basket
 * (3 by 3, 60 ticks), the yellow Vent's smoke, and from phase 3 his <b>Ember Wake</b>: each footprint burns for
 * {@link #WAKE} ticks. Standing in one costs {@link #SEAR} of an on-band player's health a second and sets them
 * burning. Nothing is placed in the world: the patches are particles and a rule, so a reset or his death clears them
 * at once and the oak never truly catches.
 */
final class KaplanEmbers {
    static final int WAKE = 80;
    /** A second in a patch, as a share of an on-band player's health. */
    static final float SEAR = 0.05F;
    /** His foot: 5 wide by 6 deep. */
    static final double FOOT_HALF_X = 2.5, FOOT_HALF_Z = 3.0;

    /**
     * A patch: a rectangle about {@code at}, or a ring from {@code inner} to {@code halfX} when {@code round}, burning
     * until game time {@code until}.
     */
    record Patch(Vec3 at, double halfX, double halfZ, boolean round, double inner, long until, String fx, String blow) {
        boolean holds(Vec3 p) {
            if (p.y < at.y - 1.0 || p.y > at.y + 3.0) return false;
            double dx = p.x - at.x, dz = p.z - at.z;
            if (!round) return Math.abs(dx) <= halfX && Math.abs(dz) <= halfZ;
            double d = Math.sqrt(dx * dx + dz * dz);
            return d <= halfX && d >= inner;
        }
    }

    private final KaplanEntity him;
    private final List<Patch> patches = new ArrayList<>();

    KaplanEmbers(KaplanEntity him) {
        this.him = him;
    }

    /** A round patch of live coal of {@code radius} at {@code at}, for {@code ticks}. */
    void coals(ServerLevel level, Vec3 at, double radius, int ticks) {
        patches.add(new Patch(at, radius, radius, true, 0.0, level.getGameTime() + ticks, "coal", "kaplan_coal"));
    }

    /** A square patch (a spilled basket). */
    void spill(ServerLevel level, Vec3 at, double half, int ticks) {
        patches.add(new Patch(at, half, half, false, 0.0, level.getGameTime() + ticks, "coal", "kaplan_coal"));
    }

    /** A ring of standing smoke (the yellow Vent). */
    void smoke(ServerLevel level, Vec3 at, double inner, double outer, int ticks, String fx) {
        patches.add(new Patch(at, outer, outer, true, inner, level.getGameTime() + ticks, fx, "kaplan_vent"));
    }

    /** His footprint at {@code at}, burning (the Ember Wake). */
    void footprint(ServerLevel level, Vec3 at) {
        patches.add(new Patch(at, FOOT_HALF_X, FOOT_HALF_Z, false, 0.0, level.getGameTime() + WAKE, "ember", "kaplan_ember_wake"));
    }

    /** Whether anything burns at {@code at}: a thrown player is never set down in it. */
    boolean burning(Vec3 at) {
        for (Patch p : patches) {
            if (p.holds(at)) return true;
        }
        return false;
    }

    int size() {
        return patches.size();
    }

    void clear() {
        patches.clear();
    }

    void tick(ServerLevel level) {
        if (patches.isEmpty()) return;
        long now = level.getGameTime();
        patches.removeIf(p -> p.until() <= now);
        boolean draw = now % 4 == 0, sear = now % 20 == 0;
        if (!draw && !sear) return;
        List<Player> players = sear ? him.actors().players(level) : List.of();
        for (Patch p : patches) {
            if (draw) draw(level, p);
            for (Player player : players) {
                if (!p.holds(player.position())) continue;
                player.hurt(BossDamage.blow(him, p.blow()), KaplanActors.share(SEAR));
                player.igniteForTicks(40);
            }
        }
    }

    private static void draw(ServerLevel level, Patch p) {
        ParticleOptions fx = KaplanEntity.FX.get(p.fx());
        int points = (int) Math.max(4.0, p.halfX() * p.halfZ() * 0.6);
        for (int i = 0; i < points; i++) {
            double dx, dz;
            if (p.round()) {
                double a = level.getRandom().nextDouble() * Math.PI * 2.0;
                double r = p.inner() + (p.halfX() - p.inner()) * Math.sqrt(level.getRandom().nextDouble());
                dx = Math.cos(a) * r;
                dz = Math.sin(a) * r;
            } else {
                dx = (level.getRandom().nextDouble() * 2.0 - 1.0) * p.halfX();
                dz = (level.getRandom().nextDouble() * 2.0 - 1.0) * p.halfZ();
            }
            level.sendParticles(fx, p.at().x + dx, p.at().y + 0.2, p.at().z + dz, 1, 0.0, 0.05, 0.0, 0.0);
        }
    }
}
