package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRig.Act;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Spit and Spray, the Regent's ranged blows (docs/bosses/02-ooze-regent.md § Attacks), both thrown as its own
 * {@link GelGlobProjectile}.
 * <ul>
 *   <li><b>Spit</b> (phase one): the top stretches up in a gulp ({@link OozeRig#SPIT_GLOB} ticks, heard at the Regent),
 *   rears and snaps forward, lobbing one glob at the <b>farthest</b> player outside it. The glob flies 20-30 ticks with
 *   its shadow under it, and comes down where the player stood when it left: walking aside is enough. 10%.</li>
 *   <li><b>Spray</b> (phase two): three pumps of the top ({@link OozeRig#SPRAY_FAN} ticks) while a line of drips runs
 *   along the ground down the middle of the fan; then a fan of {@link #FAN} globs, {@link #GAP} degrees apart, at one
 *   player. Its gaps run straight out from the Regent, so a player being pulled by Undertow stays in their gap. Each
 *   glob 8%, at most one glob per player (one volley).</li>
 * </ul>
 */
final class OozeSpit {
    static final float SPIT = 0.4F, SPRAY = 0.32F;
    static final int FAN = 5;
    static final double GAP = 12.0;
    /** Flight: 20 ticks, a tick longer for every two blocks, at most 30. */
    static final int FLIGHT_LEAST = 20, FLIGHT_MOST = 30;
    /** How far the Spray's fan reaches at least and at most; how long its drip line runs. */
    static final double FAN_LEAST = 4.0, FAN_MOST = 12.0;

    private final OozeRegentEntity regent;

    OozeSpit(OozeRegentEntity regent) {
        this.regent = regent;
    }

    /** One glob at the farthest player outside it. Never during a clench's tell (the cycle's times keep that). */
    void spit(ServerLevel level) {
        Player p = farthest();
        if (p == null) return;
        regent.aimAt(p.position());
        regent.act(Act.SPIT);
        OozeRig.sound(level, regent.position(), "gulp", 1.5F, 0.7F);
        regent.windUp(OozeRig.SPIT_GLOB, () -> {
            Vec3 at = p.isAlive() ? p.position() : regent.position();
            Vec3 from = mouth();
            GelGlobProjectile.lob(level, regent, from, at, flight(from, at), SPIT, new HashSet<>());
        });
    }

    /** A fan of globs at the nearest player outside it, its middle line dripped on the ground through the tell. */
    void spray(ServerLevel level) {
        Player p = nearest();
        if (p == null) return;
        Vec3 from = regent.position();
        Vec3 dir = new Vec3(p.getX() - from.x, 0.0, p.getZ() - from.z);
        if (dir.lengthSqr() < 1.0E-4) return;
        double reach = Mth.clamp(dir.length(), FAN_LEAST, FAN_MOST);
        Vec3 d = dir.normalize();
        regent.aimAt(p.position());
        regent.act(Act.SPRAY);
        OozeRig.sound(level, from, "spray", 1.5F, 0.8F);
        GroundLane drips = new GroundLane(from.add(d.scale(OozeInside.HALF)), from.add(d.scale(reach)), 0.3,
                OozeRig.fx(OozeRig.P_DRIP));
        regent.windUp(OozeRig.SPRAY_FAN, drips, () -> {
            Set<UUID> volley = new HashSet<>();
            Vec3 mouth = mouth();
            for (int i = 0; i < FAN; i++) {
                double turn = Math.toRadians((i - (FAN - 1) / 2.0) * GAP);
                Vec3 way = new Vec3(d.x * Math.cos(turn) - d.z * Math.sin(turn), 0.0, d.x * Math.sin(turn) + d.z * Math.cos(turn));
                Vec3 at = from.add(way.scale(reach));
                GelGlobProjectile.lob(level, regent, mouth, at, flight(mouth, at), SPRAY, volley);
            }
            OozeRig.sound(level, from, "spray", 2.0F, 1.0F);
        });
    }

    /** Where a glob leaves it: the top of its cap. */
    private Vec3 mouth() {
        return regent.position().add(0.0, OozeInside.HIGH + 0.2, 0.0);
    }

    static int flight(Vec3 from, Vec3 at) {
        double across = Math.sqrt((at.x - from.x) * (at.x - from.x) + (at.z - from.z) * (at.z - from.z));
        return Mth.clamp(FLIGHT_LEAST + (int) (across / 2.0), FLIGHT_LEAST, FLIGHT_MOST);
    }

    private @Nullable Player farthest() {
        return regent.players(OozeRegentEntity.PRESENT).stream().filter(p -> !regent.inside().holds(p))
                .max(Comparator.comparingDouble(p -> p.distanceToSqr(regent))).orElse(null);
    }

    private @Nullable Player nearest() {
        return regent.players(OozeRegentEntity.PRESENT).stream().filter(p -> !regent.inside().holds(p))
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(regent))).orElse(null);
    }
}
