package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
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
 * then zoom back to the frame?"). On the beat after a toll ({@link TollingRingEntity} keeps the phrase) it picks the next
 * player in reach in turn, and the hooked bell nearest them hums and shivers for {@link #HUM_TICKS} while a line of
 * sparks runs from it to the spot it will strike, their feet as the hum began. Then it flies the line
 * ({@link TollingBellEntity}), rests where it lands, and flies home. From the Breaking a sortie is a round: two bells
 * hum at once, at the next two players (or two bells at one player), the second humming {@link #ROUND_LAG} ticks longer,
 * so their lines land a beat apart. Each hum asks the attack director first. A sortie lands well before the next toll's
 * 20-tick tell, so nobody has to sidestep and jump at once. Server side; the model reads {@link #mask}.
 */
final class TollingRingSorties {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    /** A sortie's tell (the hum and its line of sparks), its flight, and its rest where it lands. */
    static final int HUM_TICKS = 15;
    static final int FLIGHT_TICKS = 10;
    static final int REST_TICKS = 30;
    /** In a round, the second bell's hum runs this much longer than the first's, so it lands a beat after. */
    static final int ROUND_LAG = 12;

    private final TollingRingEntity ring;
    /** Each bell out on a sortie, by its hook. */
    private final TollingBellEntity[] away = new TollingBellEntity[TollingRingBells.COUNT];
    /** A bell humming before it goes out: how long it has left, and the spot it will strike. */
    private static final class Hum {
        final int bell;
        int left;
        final Vec3 aim;

        Hum(int bell, int left, Vec3 aim) {
            this.bell = bell;
            this.left = left;
            this.aim = aim;
        }
    }

    private final List<Hum> hums = new ArrayList<>();
    /** Sorties sent: players are picked in turn, by this count. */
    private int turn;

    TollingRingSorties(TollingRingEntity ring) {
        this.ring = ring;
    }

    /** The synced value: bells out (bits 0-7) and bells humming (bits 8-15). */
    int mask() {
        int mask = 0;
        for (int i = 0; i < away.length; i++) {
            if (away[i] != null) mask |= 1 << i;
        }
        for (Hum h : hums) mask |= 1 << (8 + h.bell);
        return mask;
    }

    static boolean away(int mask, int bell) {
        return (mask >> bell & 1) != 0;
    }

    static boolean humming(int mask, int bell) {
        return (mask >> (8 + bell) & 1) != 0;
    }

    /** Whether a bell hums or is out: the Ring's next sortie waits. */
    boolean busy() {
        if (!hums.isEmpty()) return true;
        for (TollingBellEntity b : away) {
            if (b != null) return true;
        }
        return false;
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

    /** Bell {@code i} is home, or gone with its chunk or the dawn: its hook takes it back. */
    void rehang(int i) {
        away[i] = null;
        ring.syncSortie();
    }

    /** Each server tick: forgets bells that are gone, and hums or launches the bells humming. */
    void tick(ServerLevel level) {
        for (int i = 0; i < away.length; i++) {
            if (away[i] != null && away[i].isRemoved()) rehang(i);
        }
        BossParts parts = ring.parts();
        for (Hum h : List.copyOf(hums)) {
            Vec3 from = parts.restAt(TollingRingEntity.bell(h.bell));
            if (from == null || parts.broken(TollingRingEntity.bell(h.bell))) { // knocked off while it hummed
                hums.remove(h);
                ring.syncSortie();
                continue;
            }
            if (h.left % 3 == 0) sparkLine(level, from, h.aim.add(0.0, 0.75, 0.0));
            if (--h.left <= 0) {
                hums.remove(h);
                launch(level, h, from);
            }
        }
    }

    /**
     * Sends a sortie at the next player in reach in turn: one bell, or with {@code round} two, the second at the next
     * player (or a second bell at the same one). False when no bell could go.
     */
    boolean send(ServerLevel level, boolean round) {
        List<Player> reach = ring.playersInReach();
        if (reach.isEmpty() || busy()) return false;
        reach.sort(Comparator.comparingInt(Entity::getId));
        boolean sent = hum(level, reach.get(turn++ % reach.size()), HUM_TICKS);
        if (round) sent |= hum(level, reach.get((reach.size() > 1 ? turn++ : turn - 1) % reach.size()),
                HUM_TICKS + ROUND_LAG);
        return sent;
    }

    /** The hooked bell nearest {@code target} hums for {@code ticks}, aimed at their feet, if the director allows. */
    private boolean hum(ServerLevel level, LivingEntity target, int ticks) {
        int bell = nearestHooked(target);
        Vec3 from = bell < 0 ? null : ring.parts().restAt(TollingRingEntity.bell(bell));
        if (from == null || !ring.director().admit(target.getUUID(), level.getGameTime(), ticks + FLIGHT_TICKS)) {
            return false;
        }
        hums.add(new Hum(bell, ticks, target.position()));
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BELL_RESONATE, ring.getSoundSource(), 1.5F, 1.6F);
        ring.syncSortie();
        return true;
    }

    /** The bell on the hoop nearest {@code target}, not humming already: one whose hitbox stands (whole, home, its segment up). */
    private int nearestHooked(LivingEntity target) {
        int best = -1;
        double bestDistance = Double.MAX_VALUE;
        for (BossPartEntity box : ring.parts().hitboxes()) {
            if (!box.bone().startsWith("bell_")) continue;
            int bell = Integer.parseInt(box.bone().substring(5));
            if (hums.stream().anyMatch(h -> h.bell == bell)) continue;
            double distance = box.distanceToSqr(target);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = bell;
            }
        }
        return best;
    }

    private void launch(ServerLevel level, Hum hum, Vec3 from) {
        int i = hum.bell;
        TollingBellEntity bell = FrontierRegistries.TOLLING_BELL.get().create(level);
        if (bell != null) {
            bell.sortie(ring, i, from.subtract(0.0, bell.getBbHeight() / 2.0, 0.0), hum.aim);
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
        away[i].snapLoose();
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

    /** The loose bells rise from where each hung ({@code from}), the Ring's own by its UUID. */
    void spawnLoose(ServerLevel level, LivingEntity target, List<Vec3> from) {
        for (Vec3 at : from) {
            TollingBellEntity bell = FrontierRegistries.TOLLING_BELL.get().create(level);
            if (bell == null) continue;
            bell.moveTo(at.x, at.y - bell.getBbHeight() / 2.0, at.z, 0.0F, 0.0F);
            bell.tether(ring);
            bell.setTarget(target);
            level.addFreshEntity(bell);
        }
    }

    /** Its loose bells still hunting, the Ring's own. */
    private List<TollingBellEntity> loose() {
        return ring.level().getEntitiesOfClass(TollingBellEntity.class, ring.getBoundingBox().inflate(48.0),
                b -> b.ringing() && b.ownedBy(ring));
    }

    /** Any of its loose bells still ring: its shield holds. */
    boolean looseRinging() {
        return !loose().isEmpty();
    }

    /** The Last Hour: every loose bell stops hunting and flies home into the Ring. */
    void recallLoose() {
        for (TollingBellEntity bell : loose()) bell.recall();
    }

    /**
     * Breaks off the bells that go at {@code phase} and are still on the hoop (their fall is the break clip), and
     * returns where each hung: those are the loose bells that rise. A bell already knocked off by blows never rises.
     */
    List<Vec3> loosen(int phase) {
        List<Vec3> from = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            if (TollingRingBells.brokenAt(i) == phase && !ring.parts().broken(TollingRingEntity.bell(i))) {
                Vec3 at = ring.parts().restAt(TollingRingEntity.bell(i));
                ring.parts().shatter(TollingRingEntity.bell(i), true);
                if (!snap(i)) from.add(at != null ? at : ring.position()); // one out on a sortie hunts from where it is
            }
        }
        return from;
    }
}
