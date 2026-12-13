package com.cybersicilian.exile_frontier.boss.escapement;

import com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity.Blow;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Great Dial's two hands (docs/bosses/16-escapement.md § Phase 3, The Hands; #3144), risen out of the floor at 12
 * when the clock mounts the arbor. The minute hand (radius {@link #FROM} to {@link #MINUTE}) turns once in
 * {@link #MINUTE_TURN} ticks and the hour hand (to {@link #HOUR}) once in {@link #HOUR_TURN}, both clockwise. A moving
 * hand that meets a player shoves them {@link #SHOVE} blocks along its sweep (20%). Each has a pierced spade, a hole a
 * player on the floor steps through: the minute hand's at radius 11 to 13, the hour hand's at 6 to 8. In a lock the
 * hands stand still and show the arc they will sweep in the next 40 ticks in amber.
 *
 * <p>Drawn in the clock's brass dust along each hand's length, two rows high, with the spade's hole left open in the
 * low row, until the hands have models of their own (the plan's {@code DialHandEntity}; art owed).
 */
final class EscapementHands {
    static final double FROM = 3.0, MINUTE = 17.0, HOUR = 13.5, HALF = 0.6, SHOVE = 3.0;
    static final int MINUTE_TURN = 600, HOUR_TURN = 1200, ARC_TICKS = 40, GRACE = 20;
    static final double MINUTE_HOLE = 11.0, HOUR_HOLE = 6.0, HOLE = 2.0;
    /** Against the Pallet Strike's 30%: a hand's 20%. */
    static final float HAND = 0.67F;

    private final EscapementEntity clock;
    private final Map<UUID, Long> struck = new HashMap<>();
    /** Each hand's bearing, radians clockwise from 12 o'clock. */
    private double minute, hour;
    private boolean risen;
    /** The Split Second: the hands stand at 12 and 6 for good, the curtain's foot. */
    private boolean parted;

    EscapementHands(EscapementEntity clock) {
        this.clock = clock;
    }

    boolean risen() {
        return risen;
    }

    /** The hands rise out of the floor at 12. */
    void rise() {
        risen = true;
        minute = 0.0;
        hour = 0.0;
    }

    /** Dissonant's Split Second: the minute hand swings to 12 and the hour hand to 6, and they stop there. */
    void part() {
        risen = true;
        parted = true;
        minute = 0.0;
        hour = Math.PI;
    }

    boolean parted() {
        return parted;
    }

    /** The hour wedge the hour hand points into. */
    int hourWedge() {
        double turn = hour % (Math.PI * 2.0);
        return Math.min(GreatDial.SEGMENTS - 1, (int) (turn / (Math.PI * 2.0) * GreatDial.SEGMENTS));
    }

    /**
     * Whether a hand at {@code bearing}, {@code length} long with its spade's hole from {@code hole}, meets a spot
     * {@code dx}, {@code dz} from the arbor: on its line from {@link #FROM} out, within {@link #HALF} of it, and not in
     * the hole.
     */
    static boolean touches(double bearing, double length, double hole, double dx, double dz) {
        Vec3 u = GreatDial.along(bearing);
        double out = dx * u.x + dz * u.z, side = Math.abs(dx * u.z - dz * u.x);
        if (out < FROM || out > length || side > HALF) return false;
        return out < hole || out > hole + HOLE;
    }

    /** One server tick: {@code moving}, the hands sweep and shove; otherwise they stand and show their next arc. */
    void tick(ServerLevel level, boolean moving) {
        if (!risen) return;
        Vec3 centre = clock.home();
        if (moving) {
            minute += Math.PI * 2.0 / MINUTE_TURN;
            hour += Math.PI * 2.0 / HOUR_TURN;
            sweep(level, centre);
            if (clock.tickCount % 40 == 0) {
                EscapementRig.sound(level, centre.add(GreatDial.along(minute).scale(MINUTE)), EscapementRig.S_HAND_SWEEP, 2.0F, 1.0F);
            }
        } else if (clock.tickCount % 4 == 0 && !parted) {
            arc(level, centre, minute, MINUTE, Math.PI * 2.0 / MINUTE_TURN * ARC_TICKS);
            arc(level, centre, hour, HOUR, Math.PI * 2.0 / HOUR_TURN * ARC_TICKS);
        }
        if (clock.tickCount % 2 == 0) {
            draw(level, centre, minute, MINUTE, MINUTE_HOLE);
            draw(level, centre, hour, HOUR, HOUR_HOLE);
        }
    }

    private void sweep(ServerLevel level, Vec3 centre) {
        long now = level.getGameTime();
        for (Player p : clock.players(EscapementEntity.LEASH)) {
            double dx = p.getX() - centre.x, dz = p.getZ() - centre.z;
            if (Math.abs(p.getY() - centre.y) > 3.0 || struck.getOrDefault(p.getUUID(), 0L) > now) continue;
            boolean byMinute = touches(minute, MINUTE, MINUTE_HOLE, dx, dz);
            if (!byMinute && !touches(hour, HOUR, HOUR_HOLE, dx, dz)) continue;
            struck.put(p.getUUID(), now + GRACE);
            clock.strike(p, Blow.HAND, HAND, 0.0);
            double bearing = byMinute ? minute : hour;
            Vec3 on = new Vec3(Math.cos(bearing), 0.0, Math.sin(bearing)); // the way the hand sweeps, clockwise
            p.setDeltaMovement(on.scale(SHOVE * 0.4).add(0.0, 0.3, 0.0));
            p.hurtMarked = true;
        }
        struck.values().removeIf(until -> until <= now);
    }

    /** A hand along its length, two rows high; the spade's hole is open in the low row. */
    private static void draw(ServerLevel level, Vec3 centre, double bearing, double length, double hole) {
        Vec3 u = GreatDial.along(bearing);
        for (double r = FROM; r <= length; r += 1.0) {
            Vec3 at = centre.add(u.scale(r));
            level.sendParticles(EscapementRig.BRASS, at.x, at.y + 1.8, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            if (r >= hole && r <= hole + HOLE) continue;
            level.sendParticles(EscapementRig.BRASS, at.x, at.y + 0.5, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** A stopped hand's next sweep: the arc its tip will run, in amber. */
    private static void arc(ServerLevel level, Vec3 centre, double bearing, double length, double turn) {
        for (int i = 1; i <= 6; i++) {
            Vec3 at = centre.add(GreatDial.along(bearing + turn * i / 6.0).scale(length));
            level.sendParticles(EscapementRig.fx(EscapementRig.P_TRACE), at.x, at.y + 0.3, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    void save(CompoundTag tag) {
        tag.putBoolean("HandsRisen", risen);
        tag.putBoolean("HandsParted", parted);
        tag.putDouble("MinuteHand", minute);
        tag.putDouble("HourHand", hour);
    }

    void load(CompoundTag tag) {
        risen = tag.getBoolean("HandsRisen");
        parted = tag.getBoolean("HandsParted");
        minute = tag.getDouble("MinuteHand");
        hour = tag.getDouble("HourHand");
    }
}
