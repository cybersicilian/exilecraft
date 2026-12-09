package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The Gale Orrery's fine rings, every segment its own part (Ian, 2026-12-03: "the orrery, each individual ring segment
 * should be individually destructible"): the inner gimbal's hoop in eight gilt segments, and each planet's wire track
 * in four quarters ({@code tools/textures/boss_drafts/gale_orrery_rig.py} builds them as bones of their own).
 *
 * <p>Each break does something you can see coming. A gap in the gimbal leaves a lane of still air in line with it, seen
 * from above, that the gale ring's sweeping gust can't reach; the lane turns with the ring and with the hoop as it
 * turns through its pins (#2043). A planet that runs onto a gap
 * in its own track derails and flies loose there and then, before the release at half health would throw it, so it can
 * be fought while the Orrery still takes full damage.
 *
 * <p>Where a segment stands comes from the idle on the world clock ({@link BossParts#boneAt}), as every client draws it.
 */
public final class OrreryRings {
    /** The idle clip's length in ticks (24 s, {@code gale_orrery_choreo.py}), the world clock's modulus for it. */
    static final int IDLE_TICKS = 480;
    /** The gimbal hoop's segments, a bead in the middle of each. */
    public static final List<String> GIMBAL = names("gimbal_", 8);
    /** Each planet's track in quarters, in the planets' look order (A's, then B's). */
    public static final List<List<String>> TRACKS = List.of(names("orbit_a_", 4), names("orbit_b_", 4));
    /** Every ring segment: the gimbal's, then the tracks'. */
    public static final List<String> ALL = Stream.concat(GIMBAL.stream(), TRACKS.stream().flatMap(List::stream)).toList();
    /** Half a segment's arc, in degrees: an eighth of the gimbal, a quarter of a track. */
    private static final float GIMBAL_HALF = 22.5F;
    private static final float TRACK_HALF = 45.0F;

    private OrreryRings() {}

    private static List<String> names(String prefix, int count) {
        return IntStream.range(0, count).mapToObj(i -> prefix + i).toList();
    }

    /** Where {@code bone} stands {@code ahead} ticks from now, posed by the idle on the world clock; null before its first tick. */
    static @Nullable Vec3 at(GaleOrreryEntity orrery, String bone, int ahead) {
        return orrery.parts().boneAt("idle", (orrery.level().getGameTime() + ahead) % IDLE_TICKS, bone);
    }

    /** Whether {@code p} will stand, {@code ahead} ticks from now, in the still air in line with a broken gimbal segment. */
    static boolean inCalm(GaleOrreryEntity orrery, Player p, int ahead) {
        for (String segment : GIMBAL) {
            if (!orrery.parts().broken(segment)) continue;
            Vec3 gap = at(orrery, segment, ahead);
            if (gap != null && inLine(orrery.position(), gap, p.position(), GIMBAL_HALF)) return true;
        }
        return false;
    }

    /** The planet (by look) now running onto a broken quarter of its own track while still on its arm, or -1. */
    static int derailing(GaleOrreryEntity orrery, List<String> planets) {
        for (int look = 0; look < planets.size(); look++) {
            if (orrery.parts().broken(planets.get(look))) continue;
            Vec3 planet = null;
            for (String quarter : TRACKS.get(look)) {
                if (!orrery.parts().broken(quarter)) continue;
                if (planet == null) planet = at(orrery, planets.get(look), 0);
                Vec3 gap = at(orrery, quarter, 0);
                if (planet != null && gap != null && inLine(orrery.position(), gap, planet, TRACK_HALF)) return look;
            }
        }
        return -1;
    }

    /** Whether {@code b} lies within {@code half} degrees of {@code a}'s bearing from {@code centre}, seen from above. */
    static boolean inLine(Vec3 centre, Vec3 a, Vec3 b, float half) {
        double ta = Math.atan2(a.z - centre.z, a.x - centre.x);
        double tb = Math.atan2(b.z - centre.z, b.x - centre.x);
        return Math.abs(Mth.wrapDegrees((tb - ta) * Mth.RAD_TO_DEG)) <= half;
    }
}
