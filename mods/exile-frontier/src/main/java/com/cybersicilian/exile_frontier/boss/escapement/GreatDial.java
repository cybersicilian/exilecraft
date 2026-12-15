package com.cybersicilian.exile_frontier.boss.escapement;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The Great Dial's working rules (docs/bosses/16-escapement.md § Summon and arena, § Phase 2, the mainspring's snap;
 * #3144), kept by the clock about its centre, so they hold on the built dial and on any floor it is called onto.
 * <ul>
 *   <li><b>The rings.</b> Three rings round the arbor hub: inner ({@link #HUB} to {@link #INNER}), middle (to
 *   {@link #MIDDLE}) and outer (to {@link #OUTER}). From the Stopped Moment the inner turns clockwise (its edge at 1.5
 *   blocks a second) and the middle counter-clockwise (2 a second); whoever stands on one is carried round with it
 *   ({@link #carry}, the plan's fallback to Create bearings: the carry is the clock's own). A lock opens the clutches:
 *   nothing is carried while time is stopped. The turn shows as twelve brass marks moving round each ring.</li>
 *   <li><b>The mainspring's snap.</b> The outer ring's twelve segments glow along their seams for {@link #GLOW} ticks,
 *   then fall one by one, clockwise from 12, {@link #FALL_EVERY} ticks apart: the floor under each goes (through the
 *   boss's wreck, so a wipe mends it; a floor no boss may break stays, and is simply no ground to stand on), and the
 *   rings stop for good.</li>
 *   <li><b>The catch.</b> Whoever falls {@link #CATCH_DROP} blocks under the dial is caught and carried back up to the
 *   middle ring at 12, 4 or 8 o'clock over {@link #LIFT} ticks, unhurt. Whoever stands on a fallen segment that could
 *   not fall is shoved back onto the dial.</li>
 * </ul>
 * Twelve o'clock is north; the hours run clockwise seen from above.
 */
final class GreatDial {
    static final double HUB = 3.0, INNER = 10.0, MIDDLE = 17.0, OUTER = 24.0;
    /** A ring's turn, radians a tick, clockwise positive: the inner's edge at 1.5 blocks a second, the middle's at 2. */
    static final double INNER_TURN = 1.5 / 20.0 / INNER, MIDDLE_TURN = -2.0 / 20.0 / MIDDLE;
    static final int SEGMENTS = 12, GLOW = 60, FALL_EVERY = 5, LIFT = 160;
    static final double CATCH_DROP = 14.0, LIFT_TO = 15.0;
    private static final int ALL = (1 << SEGMENTS) - 1;

    /** One player on a gear-lift: from where they were caught to where it sets them down, and how far along. */
    private static final class Lift {
        final Vec3 from, to;
        int tick;

        Lift(Vec3 from, Vec3 to) {
            this.from = from;
            this.to = to;
        }
    }

    private final Map<UUID, Lift> lifts = new HashMap<>();
    /** The outer segments that have fallen, a bit each from 12 o'clock; ticks into the snap (-1, none). */
    private int fallen, snap = -1;
    /** How far each ring has turned, for its marks. */
    private double innerAt, middleAt;

    // ---- the dial's geometry ----

    /** Which ring a spot {@code r} blocks from the arbor is on: 0 the hub, 1 inner, 2 middle, 3 outer, 4 off the dial. */
    static int ring(double r) {
        return r < HUB ? 0 : r < INNER ? 1 : r < MIDDLE ? 2 : r <= OUTER ? 3 : 4;
    }

    /** The hour wedge (0 to 11, 0 from 12 o'clock to 1) a spot {@code dx}, {@code dz} from the arbor lies in. */
    static int hour(double dx, double dz) {
        double bearing = Math.atan2(dx, -dz);
        if (bearing < 0.0) bearing += Math.PI * 2.0;
        return Mth.clamp((int) (bearing / (Math.PI * 2.0) * SEGMENTS), 0, SEGMENTS - 1);
    }

    /** The unit vector, seen from above, at {@code bearing} radians clockwise from 12 o'clock (north). */
    static Vec3 along(double bearing) {
        return new Vec3(Math.sin(bearing), 0.0, -Math.cos(bearing));
    }

    /** How far the ring under {@code at} carries it in one tick, about {@code centre}; zero off the two turning rings. */
    static Vec3 carried(Vec3 centre, Vec3 at) {
        double dx = at.x - centre.x, dz = at.z - centre.z;
        int ring = ring(Math.sqrt(dx * dx + dz * dz));
        if (ring != 1 && ring != 2) return Vec3.ZERO;
        double turn = ring == 1 ? INNER_TURN : MIDDLE_TURN, cos = Math.cos(turn), sin = Math.sin(turn);
        return new Vec3(dx * cos - dz * sin - dx, 0.0, dx * sin + dz * cos - dz);
    }

    // ---- both sides: the carry ----

    /**
     * Carries whoever stands on a turning ring. A player moves on their own client, so there the local player is
     * carried; the server leaves players to their clients and has nothing else on the dial to carry (the clock's own
     * things walk or fly).
     */
    void carry(EscapementEntity clock) {
        if (!clock.level().isClientSide || !clock.ringsTurning() || clock.locking()) return;
        Vec3 centre = clock.dialCentre();
        if (centre == null) return;
        for (Player p : clock.level().players()) {
            if (!p.isLocalPlayer() || !p.onGround() || Math.abs(p.getY() - centre.y) > 1.5) continue;
            Vec3 by = carried(centre, p.position());
            if (by.lengthSqr() > 0.0) p.move(MoverType.SELF, by);
        }
    }

    // ---- server: the snap, the catch and the marks ----

    boolean fallen(int segment) {
        return (fallen & (1 << segment)) != 0;
    }

    boolean snapping() {
        return snap >= 0;
    }

    /** The mainspring snaps: the outer ring's seams glow, then its segments fall from 12 on. */
    void snap() {
        if (fallen != ALL) snap = 0;
    }

    void tick(ServerLevel level, EscapementEntity clock) {
        Vec3 centre = clock.dialCentre();
        if (centre == null) return;
        if (clock.ringsTurning() && !clock.locking()) {
            innerAt += INNER_TURN;
            middleAt += MIDDLE_TURN;
            if (clock.tickCount % 10 == 0) {
                marks(level, centre, (HUB + INNER) / 2.0, innerAt);
                marks(level, centre, (INNER + MIDDLE) / 2.0, middleAt);
            }
        }
        if (snap >= 0) tickSnap(level, clock, centre);
        if (fallen != 0 && clock.tickCount % 20 == 0) rim(level, centre);
        catchFallers(level, clock, centre);
        tickLifts(level);
    }

    private void tickSnap(ServerLevel level, EscapementEntity clock, Vec3 centre) {
        snap++;
        if (snap <= GLOW) {
            if (snap % 4 == 0) for (int i = 0; i < SEGMENTS; i++) seam(level, centre, i);
            return;
        }
        int since = snap - GLOW - 1;
        if (since % FALL_EVERY != 0) return;
        int segment = since / FALL_EVERY;
        if (segment < SEGMENTS) drop(level, clock, centre, segment);
        else snap = -1;
    }

    /** One segment goes: its numeral flares, its floor falls away. */
    private void drop(ServerLevel level, EscapementEntity clock, Vec3 centre, int segment) {
        fallen |= 1 << segment;
        Vec3 numeral = centre.add(along((segment + 0.5) * Math.PI / 6.0).scale((MIDDLE + OUTER) / 2.0));
        level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), numeral.x, numeral.y + 0.5, numeral.z, 30, 2.0, 0.3, 2.0, 0.2);
        EscapementRig.sound(level, numeral, EscapementRig.S_PALLET_SLAM, 3.0F, 0.6F + segment * 0.04F);
        if (!clock.wreck().griefs(level)) return;
        int floor = Mth.floor(centre.y) - 1, cx = Mth.floor(centre.x), cz = Mth.floor(centre.z), reach = Mth.ceil(OUTER);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double r = Math.sqrt(dx * dx + dz * dz);
                if (r <= MIDDLE || r > OUTER || hour(dx, dz) != segment) continue;
                clock.wreck().alter(level, new BlockPos(cx + dx, floor, cz + dz), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** Whoever fell under the dial rides a lift back; whoever stands on a fallen segment's ghost is shoved in. */
    private void catchFallers(ServerLevel level, EscapementEntity clock, Vec3 centre) {
        for (Player p : level.players()) { // not the clock's own list: a faller is far under its box
            if (!p.isAlive() || p.isSpectator() || p.isCreative() || lifts.containsKey(p.getUUID())) continue;
            double dx = p.getX() - centre.x, dz = p.getZ() - centre.z, r = Math.sqrt(dx * dx + dz * dz);
            if (p.getY() < centre.y - CATCH_DROP && r <= OUTER + 16.0) {
                int at = hour(dx, dz), lift = at < 2 || at >= 10 ? 0 : at < 6 ? 4 : 8;
                Vec3 to = centre.add(along(lift * Math.PI / 6.0).scale(LIFT_TO)).add(0.0, 0.1, 0.0);
                lifts.put(p.getUUID(), new Lift(p.position(), to));
                EscapementRig.sound(level, p.position(), EscapementRig.S_RING_TURN, 2.0F, 1.4F);
            } else if (r > MIDDLE && r <= OUTER && fallen(hour(dx, dz)) && p.onGround()
                    && Math.abs(p.getY() - centre.y) < 1.5 && clock.tickCount % 5 == 0) {
                Vec3 in = new Vec3(-dx, 0.0, -dz).normalize();
                p.setDeltaMovement(in.scale(0.6).add(0.0, 0.3, 0.0));
                p.hurtMarked = true;
            }
        }
    }

    private void tickLifts(ServerLevel level) {
        Iterator<Map.Entry<UUID, Lift>> it = lifts.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Lift> e = it.next();
            Player p = level.getPlayerByUUID(e.getKey());
            Lift lift = e.getValue();
            if (p == null || !p.isAlive() || ++lift.tick > LIFT) {
                it.remove();
                continue;
            }
            p.resetFallDistance();
            if (lift.tick % 2 != 0 && lift.tick < LIFT) continue;
            Vec3 at = lift.from.lerp(lift.to, lift.tick / (double) LIFT);
            p.teleportTo(at.x, at.y, at.z);
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked = true;
            if (lift.tick % 20 == 0) EscapementRig.sound(level, at, EscapementRig.S_WINDING, 1.0F, 1.2F);
        }
    }

    boolean lifting(UUID player) {
        return lifts.containsKey(player);
    }

    // ---- what shows ----

    /** Twelve brass marks round a ring at {@code radius}, turned {@code by}: the floor's moving numerals. */
    private static void marks(ServerLevel level, Vec3 centre, double radius, double by) {
        for (int i = 0; i < SEGMENTS; i++) {
            Vec3 at = centre.add(along(by + i * Math.PI / 6.0).scale(radius));
            level.sendParticles(EscapementRig.BRASS, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** A segment's two seams and its inner edge, glowing before it falls. */
    private static void seam(ServerLevel level, Vec3 centre, int segment) {
        double from = segment * Math.PI / 6.0;
        for (double r = MIDDLE; r <= OUTER; r += 1.0) {
            Vec3 at = centre.add(along(from).scale(r));
            level.sendParticles(EscapementRig.fx(EscapementRig.P_SPARK), at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        for (int i = 0; i <= 4; i++) {
            Vec3 at = centre.add(along(from + i * Math.PI / 24.0).scale(MIDDLE));
            level.sendParticles(EscapementRig.fx(EscapementRig.P_TRACE), at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** The dial's new edge, along the fallen segments. */
    private void rim(ServerLevel level, Vec3 centre) {
        for (int i = 0; i < SEGMENTS; i++) {
            if (!fallen(i)) continue;
            for (int k = 0; k < 4; k++) {
                Vec3 at = centre.add(along((i + k / 4.0) * Math.PI / 6.0).scale(MIDDLE));
                level.sendParticles(EscapementRig.BRASS, at.x, at.y + 0.15, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    void clear() {
        lifts.clear();
        snap = -1;
    }

    void save(CompoundTag tag) {
        tag.putInt("DialFallen", snap >= 0 ? ALL : fallen); // a snap cut short by a restart has run its course
    }

    void load(CompoundTag tag) {
        fallen = tag.getInt("DialFallen");
        snap = -1;
    }
}
