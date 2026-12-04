package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Tolling Ring's bells out on sorties (#2038; Ian, 2026-12-03: "Maybe the bells detach and attack the player and
 * then zoom back to the frame?"). On the beat after a toll, every second bar in phase one and every bar after, it picks
 * the next player in reach in turn, and the hooked bell nearest them hums and shivers for {@link #HUM_TICKS} while a
 * line of sparks runs from it to the spot it will strike, their feet as the hum began. Then it flies the line ({@link TollingBellEntity}),
 * rests where it lands, and flies home. It lands {@code HUM_TICKS + FLIGHT_TICKS} after the toll, before the next
 * toll's 20-tick tell, so nobody has to sidestep and jump at once. Server side; the model reads {@link #mask}.
 */
final class TollingRingSorties {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    /** A sortie's tell (the hum and its line of sparks), its flight, and its rest where it lands. */
    static final int HUM_TICKS = 15;
    static final int FLIGHT_TICKS = 10;
    static final int REST_TICKS = 30;

    private final TollingRingEntity ring;
    /** Each bell out on a sortie, by its hook. */
    private final TollingBellEntity[] away = new TollingBellEntity[TollingRingBells.COUNT];
    /** The bell humming before it goes out (-1 none), how long it has left, and the spot it will strike. */
    private int humBell = -1;
    private int humLeft;
    private Vec3 aim = Vec3.ZERO;
    /** Tolls rung this fight; a sortie follows every second one in phase one. */
    private int tolls;
    /** Sorties sent: players are picked in turn, by this count. */
    private int turn;

    TollingRingSorties(TollingRingEntity ring) {
        this.ring = ring;
    }

    /** The synced value: bells out (bits 0-7) and the humming bell plus one (bits 8-11). */
    int mask() {
        int mask = 0;
        for (int i = 0; i < away.length; i++) {
            if (away[i] != null) mask |= 1 << i;
        }
        return mask | (humBell + 1) << 8;
    }

    static boolean away(int mask, int bell) {
        return (mask >> bell & 1) != 0;
    }

    static boolean humming(int mask, int bell) {
        return (mask >> 8) - 1 == bell;
    }

    /** Where the bell on {@code bone} is while it's out (the middle of its entity), else null. */
    @Nullable Vec3 at(String bone) {
        for (int i = 0; i < away.length; i++) {
            if (away[i] != null && bone.equals(TollingRingEntity.bell(i))) {
                return away[i].position().add(0.0, away[i].getBbHeight() / 2.0, 0.0);
            }
        }
        return null;
    }

    /** A toll has landed. */
    void tolled() {
        tolls++;
    }

    /** Bell {@code i} is home, or gone with its chunk or the dawn: its hook takes it back. */
    void rehang(int i) {
        away[i] = null;
        ring.syncSortie();
    }

    /** Each server tick: forgets bells that are gone, then hums, launches or starts a sortie on the beat after a toll. */
    void tick(ServerLevel level, int tollTimer) {
        for (int i = 0; i < away.length; i++) {
            if (away[i] != null && away[i].isRemoved()) rehang(i);
        }
        BossParts parts = ring.parts();
        if (humBell >= 0) {
            Vec3 from = parts.restAt(TollingRingEntity.bell(humBell));
            if (from == null || parts.broken(TollingRingEntity.bell(humBell))) { // knocked off while it hummed
                humBell = -1;
                ring.syncSortie();
                return;
            }
            if (humLeft % 3 == 0) sparkLine(level, from, aim.add(0.0, 0.75, 0.0));
            if (--humLeft <= 0) launch(level, from);
            return;
        }
        if (tollTimer != 1 || tolls == 0 || (ring.phase() == 1 && tolls % 2 == 0)) return;
        List<Player> reach = ring.playersInReach();
        if (reach.isEmpty()) return;
        reach.sort(Comparator.comparingInt(Entity::getId));
        LivingEntity target = reach.get(turn++ % reach.size());
        int bell = nearestHooked(target);
        Vec3 from = bell < 0 ? null : parts.restAt(TollingRingEntity.bell(bell));
        if (from == null) return;
        humBell = bell;
        humLeft = HUM_TICKS;
        aim = target.position();
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BELL_RESONATE, ring.getSoundSource(), 1.5F, 1.6F);
        ring.syncSortie();
    }

    /** The bell on the hoop nearest {@code target}: one whose hitbox stands (whole, home, its segment up). */
    private int nearestHooked(LivingEntity target) {
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (BossPartEntity box : ring.parts().hitboxes()) {
            if (!box.bone().startsWith("bell_")) continue;
            double distance = box.distanceToSqr(target);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = Integer.parseInt(box.bone().substring(5));
            }
        }
        return best;
    }

    private void launch(ServerLevel level, Vec3 from) {
        int i = humBell;
        humBell = -1;
        TollingBellEntity bell = FrontierRegistries.TOLLING_BELL.get().create(level);
        if (bell != null) {
            bell.sortie(ring, i, from.subtract(0.0, bell.getBbHeight() / 2.0, 0.0), aim);
            level.addFreshEntity(bell);
            away[i] = bell;
        }
        ring.syncSortie();
    }

    private static void sparkLine(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 span = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(span.length() / 0.6));
        for (int k = 0; k <= steps; k++) {
            Vec3 p = from.add(span.scale(k / (double) steps));
            level.sendParticles(FX.get("spark"), p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    /**
     * Bell {@code i} breaks off at a phase change. Out on a sortie, its chain snaps where it is and it hunts from there
     * (true: no loose bell rises from the hoop for it).
     */
    boolean snap(int i) {
        if (away[i] == null) return false;
        away[i].untether();
        away[i] = null;
        ring.syncSortie();
        return true;
    }

    /** Bell {@code i} is knocked off by blows: out on a sortie, it shatters where it is. */
    void knockedOff(int i) {
        if (away[i] == null) return;
        away[i].discard();
        away[i] = null;
        ring.syncSortie();
    }

    /**
     * Hoop segment {@code i} is down, so bell {@code i} has nothing to hang from: out on a sortie it can't come home and
     * drops silent where it is; on the hoop it falls off. Either way it's knocked off and won't rise as a loose bell.
     */
    void strand(int i) {
        TollingBellEntity out = away[i];
        if (out == null) {
            ring.parts().shatter(TollingRingEntity.bell(i), false);
            return;
        }
        away[i] = null;
        ring.parts().shatter(TollingRingEntity.bell(i), true);
        out.ground();
        ring.syncSortie();
    }
}
