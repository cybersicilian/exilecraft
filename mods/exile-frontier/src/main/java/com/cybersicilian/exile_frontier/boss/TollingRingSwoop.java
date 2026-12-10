package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Tolling Ring's swoop (Ian, 2026-12-03: bring it into the fight): its answer to a player who keeps away, and every
 * other big swing of its own. A lane is marked on the ground from a run-up at least {@link #MIN_RANGE} behind its mark,
 * through where they stand, and on past them; the Ring pulls back up the lane, turns down it and leans back, then dives
 * nose first and runs the lane low, its bells at head height, striking everyone it passes. At the far end it flares out
 * and hangs low ({@link #HANG}), the window to strike back, and rises again. Step out of the lane; jumping does not clear
 * it. Its clip ({@code swoop}) keeps the same clock. Server side.
 */
final class TollingRingSwoop {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    static final String CLIP = "swoop";
    /** Ticks from the cue: the dive starts, the run ends at the lane's far end, it starts to rise, it is back up. */
    static final int TELL = 30;
    static final int END = 50;
    static final int HANG = 40;
    static final int RISE = 20;
    static final int LENGTH = END + HANG + RISE;
    /** Its shortest run-up behind the mark; after a move, a partner at least this far off gets the swoop next. */
    static final double MIN_RANGE = 10.0;
    /** How far past the player the lane runs, and its longest. */
    private static final double PAST = 4.0;
    private static final double LONGEST = 24.0;
    /** How far either side of the lane's line it strikes: the crown's half-width. */
    static final double HALF = 3.0;
    /** A struck player's share of their health. */
    private static final float SHARE = 0.25F;
    /** How far it draws back past the run-up as it leans into the tell, and how long it takes getting there. */
    private static final double DRAW = 1.5;
    private static final int PULL = 20;

    private final TollingRingEntity ring;
    private int t = -1;
    private Vec3 from = Vec3.ZERO;
    /** The lane on the ground, from under the Ring to its far end. */
    private Vec3 a = Vec3.ZERO;
    private Vec3 c = Vec3.ZERO;
    private float yaw;
    private double top;
    private final Set<UUID> struck = new HashSet<>();

    TollingRingSwoop(TollingRingEntity ring) {
        this.ring = ring;
    }

    boolean busy() {
        return t >= 0;
    }

    /** Whether its lane is still being drawn. */
    boolean telling() {
        return t >= 0 && t < TELL;
    }

    /** Whether it hangs low at the lane's end. */
    boolean hanging() {
        return t >= END && t < END + HANG;
    }

    /**
     * Marks a lane through {@code target}, from the side the Ring is on, and winds up the swoop down it, unless the
     * director has no room for it.
     */
    boolean start(ServerLevel level, LivingEntity target) {
        if (ring.revealing()) return false;
        double y = target.getY();
        Vec3 mark = new Vec3(target.getX(), y, target.getZ());
        Vec3 back = new Vec3(ring.getX() - mark.x, 0.0, ring.getZ() - mark.z);
        Vec3 dir = back.lengthSqr() < 1.0 ? Vec3.directionFromRotation(0.0F, ring.getYRot()) : back.normalize().reverse();
        dir = new Vec3(dir.x, 0.0, dir.z).normalize();
        double runUp = Mth.clamp(back.length(), MIN_RANGE, LONGEST - PAST);
        if (!ring.director().admit(target.getUUID(), level.getGameTime(), TELL + 6)) return false;
        from = ring.position();
        a = mark.subtract(dir.scale(runUp));
        c = mark.add(dir.scale(PAST));
        top = Math.max(from.y, y + TollingRingEntity.HOVER);
        yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0F;
        face();
        struck.clear();
        t = 0;
        ring.cue(TollingRingEntity.SWOOP_EVENT, CLIP);
        ring.windup(TELL, new GroundLane(a, c, HALF, FX.get("strike")), () -> {});
        ring.playSound(SoundEvents.BELL_BLOCK, 4.0F, 0.5F); // its warning toll
        return true;
    }

    void stop() {
        t = -1;
    }

    /** It lingers at the lane's end longer (a string read clean leaves it dazed). */
    void linger(int ticks) {
        if (t >= END) t = Math.max(END, t - ticks);
    }

    /** Server, each tick of the fight: carries the Ring along the swoop and strikes whoever the run passes. */
    boolean fly(ServerLevel level) {
        if (t < 0) return false;
        if (++t > LENGTH) {
            t = -1;
            return false;
        }
        Vec3 dir = c.subtract(a).normalize();
        Vec3 drawn = new Vec3(a.x - dir.x * DRAW, top, a.z - dir.z * DRAW);
        Vec3 at;
        if (t <= TELL) { // it pulls back up the lane to the top of its dive, leaning back, and holds there
            double u = smooth(t / (double) PULL);
            at = from.lerp(drawn, u);
        } else if (t <= END) { // nose first down the lane: low by two fifths of the way, then skimming it
            double u = (t - TELL) / (double) (END - TELL);
            Vec3 flat = drawn.lerp(new Vec3(c.x, top, c.z), smooth(u));
            double low = a.y + TollingRingDrop.LOW;
            at = new Vec3(flat.x, Mth.lerp(smooth(u / 0.4), top, low), flat.z);
        } else if (t < END + HANG) {
            at = new Vec3(c.x, c.y + TollingRingDrop.LOW, c.z);
        } else {
            double u = smooth((t - END - HANG) / (double) RISE);
            at = new Vec3(c.x, Mth.lerp(u, c.y + TollingRingDrop.LOW, c.y + TollingRingEntity.HOVER), c.z);
        }
        face();
        ring.carryTo(at);
        if (t > TELL && t <= END) strike(level, at, dir);
        return true;
    }

    /** The run: everyone within the crown's reach of it, standing near the lane, is struck once and thrown aside. */
    private void strike(ServerLevel level, Vec3 at, Vec3 dir) {
        if (at.y > a.y + 2.5) return; // still coming down
        for (Player p : level.getEntitiesOfClass(Player.class, ring.getBoundingBox().inflate(HALF, 2.5, HALF),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && !struck.contains(p.getUUID())
                        && Mth.square(p.getX() - at.x) + Mth.square(p.getZ() - at.z) <= HALF * HALF
                        && p.getY() < at.y + 2.0)) {
            struck.add(p.getUUID());
            if (!p.hurt(TollingRingNotes.damage(ring, "tolling_ring_swoop"), p.getMaxHealth() * SHARE)) continue;
            // thrown off the lane, to whichever side they stood, and on along it
            Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
            double s = Math.signum((p.getX() - at.x) * side.x + (p.getZ() - at.z) * side.z);
            Vec3 push = side.scale(s == 0.0 ? 1.0 : s).add(dir.scale(0.6)).normalize().scale(1.0);
            p.push(push.x, 0.4, push.z);
            p.hurtMarked = true;
            ring.drewBlood(p);
            BossImpact.shake(level, p.position(), 10.0, 0.4F, 10);
            BossImpact.hitStop(ring, p, 3);
            level.sendParticles(FX.get("spark"), p.getX(), p.getY() + 1.0, p.getZ(), 12, 0.3, 0.4, 0.3, 0.2);
            ring.playSound(SoundEvents.BELL_BLOCK, 3.0F, 0.9F);
        }
    }

    /** It keeps facing down the lane, so the clip's lean and dive point where it goes. */
    private void face() {
        ring.setYRot(yaw);
        ring.setYBodyRot(yaw);
        ring.setYHeadRot(yaw);
    }

    private static double smooth(double x) {
        x = Mth.clamp(x, 0.0, 1.0);
        return x * x * (3.0 - 2.0 * x);
    }
}
