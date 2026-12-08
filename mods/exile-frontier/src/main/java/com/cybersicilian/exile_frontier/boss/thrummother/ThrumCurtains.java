package com.cybersicilian.exile_frontier.boss.thrummother;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Phase two's curtain (docs/bosses/04-thrummother.md § Phase 2, #2581): a floor-to-dome wall of bees {@link #THICK}
 * blocks thick from the dance floor's edge ({@link #INNER}) to the wall, turning one spoke every 40 ticks
 * ({@link #TURN} degrees a tick) clockwise, so its tip at radius 12 moves 3.1 blocks a second, slower than a walk. One
 * 3-wide gap glows gold where the bees thin, in band 2 or band 3, the bands taking turns every {@link #GAP_EVERY} ticks;
 * the gap's next place glows {@link #GAP_WARN} ticks before it moves. A pipe stalls it {@link #STALL} ticks and turns
 * it the other way ({@link #reverse}); a dance's strike peels a gap at the strike's band for {@link #PEEL} ticks
 * ({@link #peel}). Touching it does 20% and pushes you out the side it has already passed. A Dissonant world's third
 * phase stands a second one opposite (the Cluster), each with its own gap.
 *
 * <p>Nothing here is random: the same turn, gaps and stand play in every fight. A curtain that has just stood
 * ({@link #raise}) holds still and only pushes, with no damage, until it starts to turn. The state is the queen's
 * (server); each curtain is shown by a {@link ThrumCurtainEntity} at the centre, which every client draws and which
 * carries its drone. A lit smoke pot's column parts it (#2580): no bees fill a cell in smoke, a second gap.
 */
final class ThrumCurtains {
    static final double INNER = 4.0, THICK = 3.0, HEIGHT = 14.0;
    /** Degrees a tick: 30 (one spoke) every 40 ticks. */
    static final double TURN = 30.0 / 40.0;
    static final int STALL = 20, GAP_EVERY = 160, GAP_WARN = 40, PEEL = 60, TOUCH_EVERY = 20;
    /** Its touch: 20% of an on-band player, a share of her charge's 30%. */
    static final float TOUCH = 20.0F / 30.0F;
    /** Half a gap's width along the arm (it is 3 blocks across). */
    private static final double GAP_HALF = 1.5;

    /** One curtain: where it points (degrees clockwise from north), which way it turns, and its gaps. */
    static final class Curtain {
        double angle;
        int dir = 1;
        int stall, stand, clock, gapBand = 2;
        final int[] peelLeft = new int[ThrumDance.BANDS + 1];
        @Nullable ThrumCurtainEntity shown;

        Curtain(double angle, int stand) {
            this.angle = angle;
            this.stand = stand;
        }

        int nextGap() {
            return gapBand == 2 ? 3 : 2;
        }

        boolean gapWarned() {
            return clock % GAP_EVERY >= GAP_EVERY - GAP_WARN;
        }
    }

    private final ThrummotherEntity queen;
    private final List<Curtain> curtains = new ArrayList<>();
    private final Map<UUID, Long> touched = new HashMap<>();

    ThrumCurtains(ThrummotherEntity queen) {
        this.queen = queen;
    }

    boolean up() {
        return !curtains.isEmpty();
    }

    int count() {
        return curtains.size();
    }

    List<Curtain> all() {
        return curtains;
    }

    /** Stands a curtain on {@code spoke}: it holds still for {@code stand} ticks, pushing anyone in it out, then turns. */
    Curtain raise(ServerLevel level, double spoke, int stand) {
        Curtain c = new Curtain(norm(spoke * 30.0), stand);
        curtains.add(c);
        show(level, c);
        return c;
    }

    /** The pipe: every curtain stalls, then turns the other way. */
    void reverse() {
        for (Curtain c : curtains) c.stall = STALL;
    }

    /** A strike peeled the bees off at {@code band}: every curtain is open there for {@link #PEEL} ticks. */
    void peel(int band) {
        for (Curtain c : curtains) c.peelLeft[Mth.clamp(band, 1, ThrumDance.BANDS)] = PEEL;
    }

    /** Where {@code c} will point {@code ahead} ticks from now, in spokes (0 to 12, fractional), stand and stall counted. */
    static double spokeIn(Curtain c, int ahead) {
        int left = ahead - Math.min(ahead, c.stand);
        int dir = c.dir;
        if (c.stall > 0) {
            int still = Math.min(left, c.stall);
            left -= still;
            if (still == c.stall) dir = -dir;
        }
        return norm(c.angle + dir * TURN * left) / 30.0;
    }

    /** Degrees brought into 0 to 360. */
    static double norm(double degrees) {
        double d = degrees % 360.0;
        return d < 0.0 ? d + 360.0 : d;
    }

    /** How many spokes apart two dial positions are, the short way round. */
    static double spokesApart(double a, double b) {
        double d = Math.abs(a - b) % ThrumDance.SPOKES;
        return Math.min(d, ThrumDance.SPOKES - d);
    }

    /** Whether any curtain will be within {@code within} spokes of {@code spoke} in {@code ahead} ticks. */
    boolean near(int spoke, int ahead, double within) {
        for (Curtain c : curtains) {
            if (spokesApart(spokeIn(c, ahead), spoke) <= within) return true;
        }
        return false;
    }

    /** The spoke the Fan aims at: three behind the first curtain, among those it has just left. */
    int behind() {
        Curtain c = curtains.get(0);
        return Math.floorMod((int) Math.round(c.angle / 30.0) - 3 * c.dir, ThrumDance.SPOKES);
    }

    /** Server, every tick: they turn, their gaps move, and whoever is in one is pushed out. */
    void tick(ServerLevel level) {
        for (Curtain c : curtains) {
            if (c.stand > 0) {
                c.stand--;
            } else if (c.stall > 0) {
                if (--c.stall == 0) c.dir = -c.dir;
            } else {
                c.angle = norm(c.angle + c.dir * TURN);
                if (++c.clock % GAP_EVERY == 0) c.gapBand = c.nextGap();
            }
            for (int b = 1; b <= ThrumDance.BANDS; b++) if (c.peelLeft[b] > 0) c.peelLeft[b]--;
            show(level, c);
            if (queen.tickCount % 20 == 0) {
                Vec3 mid = queen.centre().add(ThrumDance.alongDegrees(c.angle).scale(10.0)).add(0.0, 3.0, 0.0);
                ThrumRig.sound(level, mid, "curtain", 2.5F, 0.9F); // heard where it is, never silent behind you
            }
        }
        touch(level);
    }

    /** Anyone inside a curtain's bees: pushed out the side it has passed, and hurt unless it is still standing. */
    private void touch(ServerLevel level) {
        long now = level.getGameTime();
        Vec3 centre = queen.centre();
        for (Player p : queen.players(ThrummotherEntity.WALL + 4.0)) {
            Curtain c = in(p.position());
            if (c == null) continue;
            double b = Math.toRadians(bearing(centre, p.position()));
            Vec3 passed = new Vec3(Math.cos(b), 0.0, Math.sin(b)).scale(-c.dir); // the side it turned away from
            if (c.stand > 0) { // still standing: it only clears its spoke
                p.setDeltaMovement(passed.scale(0.6).add(0.0, 0.2, 0.0));
                p.hurtMarked = true;
                continue;
            }
            if (touched.getOrDefault(p.getUUID(), Long.MIN_VALUE) > now) continue;
            touched.put(p.getUUID(), now + TOUCH_EVERY);
            queen.strike(p, TOUCH, Vec3.ZERO, 0.0);
            p.setDeltaMovement(passed.scale(0.8).add(0.0, 0.25, 0.0));
            p.hurtMarked = true;
        }
    }

    /** Bearing of {@code at} from {@code centre}, degrees clockwise from north, as the dial counts. */
    static double bearing(Vec3 centre, Vec3 at) {
        return Math.toDegrees(Math.atan2(at.x - centre.x, -(at.z - centre.z)));
    }

    /** The curtain whose bees fill {@code at}, or null: past its gap, its peels and the dance floor. */
    @Nullable Curtain in(Vec3 at) {
        for (Curtain c : curtains) {
            if (solid(c, at)) return c;
        }
        return null;
    }

    /** Whether bees fill {@code at} in any curtain. */
    boolean solidAt(Vec3 at) {
        return in(at) != null;
    }

    private boolean solid(Curtain c, Vec3 at) {
        Vec3 centre = queen.centre();
        double r = Math.hypot(at.x - centre.x, at.z - centre.z);
        if (r < INNER || r > ThrummotherEntity.WALL + 1.0 || at.y < centre.y - 1.0 || at.y > centre.y + HEIGHT) {
            return false;
        }
        double d = Math.toRadians(Mth.wrapDegrees(bearing(centre, at) - c.angle));
        if (Math.abs(d) >= Math.PI / 2 || Math.abs(r * Math.sin(d)) > THICK / 2.0) return false;
        int band = ThrumDance.bandOf(centre, at);
        if (c.peelLeft[band] > 0 || queen.chamber().smoke(at)) return false;
        return Math.abs(r - mid(c.gapBand)) > GAP_HALF;
    }

    /** The middle of band {@code band}, blocks from the centre. */
    static double mid(int band) {
        return ThrumDance.BAND * band - ThrumDance.BAND / 2.0;
    }

    /** Its show: one entity at the centre per curtain, its angle, gap, warning and peels synced. */
    private void show(ServerLevel level, Curtain c) {
        if (c.shown == null || c.shown.isRemoved()) {
            ThrumCurtainEntity e = ThrumRegistry.CURTAIN.get().create(level);
            if (e == null) return;
            Vec3 at = queen.centre();
            e.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            level.addFreshEntity(e);
            c.shown = e;
        }
        int peels = 0;
        for (int b = 1; b <= ThrumDance.BANDS; b++) if (c.peelLeft[b] > 0) peels |= 1 << b;
        c.shown.show((float) c.angle, c.gapBand, c.gapWarned() ? c.nextGap() : 0, peels, c.stand > 0);
    }

    /** All curtains come down: her death, her reset. */
    void clear() {
        for (Curtain c : curtains) if (c.shown != null) c.shown.discard();
        curtains.clear();
        touched.clear();
    }
}
