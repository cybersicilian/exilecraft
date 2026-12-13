package com.cybersicilian.exile_frontier.boss.echoes;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where the Broken Chord's circles may stand on its slab and its islands (docs/bosses/21-echoes.md § The Broken Chord;
 * #3111): who can reach an island at a walk, and a spot kept a circle's width inside its edges.
 */
final class ChordGround {
    private ChordGround() {
    }

    /** How many of those who can answer stand on island {@code i} or one quiet gap from it. */
    static int reach(EchoShard shard, int[] on, int i) {
        int n = on[i];
        if (!shard.humming(i)) n += on[(i + 3) & 3];
        if (!shard.humming((i + 1) & 3)) n += on[(i + 1) & 3];
        return n;
    }

    /** Whether a player on island {@code from} can walk to island {@code to}: the same one, or across one quiet gap. */
    static boolean crosses(EchoShard shard, int from, int to) {
        if (from == to) return true;
        if (((to + 3) & 3) == from) return !shard.humming(to);
        return ((to + 1) & 3) == from && !shard.humming((to + 1) & 3);
    }

    /** {@code at} brought inside the slab (island {@code island}, or the whole slab for -1), a circle's width from any edge. */
    static Vec3 clamp(EchoShard shard, Vec3 at, int island) {
        Vec3 well = shard.well();
        double t = Math.toRadians(-shard.turn()), c = Math.cos(t), s = Math.sin(t);
        double x = at.x - well.x, z = at.z - well.z, u = x * c - z * s, v = x * s + z * c;
        double far = EchoShard.CHORD_HALF - ChordFight.UNISON_R - 1.0;
        if (island < 0) {
            u = Mth.clamp(u, -far, far);
            v = Mth.clamp(v, -far, far);
        } else {
            double su = island == 0 || island == 3 ? 1.0 : -1.0, sv = island <= 1 ? 1.0 : -1.0;
            u = su * Mth.clamp(u * su, ChordFight.EDGE, far);
            v = sv * Mth.clamp(v * sv, ChordFight.EDGE, far);
        }
        return new Vec3(well.x + u * c + v * s, at.y, well.z - u * s + v * c);
    }
}
