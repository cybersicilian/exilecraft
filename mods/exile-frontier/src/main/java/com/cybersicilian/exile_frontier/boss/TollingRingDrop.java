package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Tolling Ring's crown drop (the plan's Hourstrike; Ian, 2026-12-03: bring it into the fight). A circle is marked on
 * the ground round one player's spot, fixed once drawn; the Ring glides over it, its bells drawn out and humming, holds,
 * and drops onto it: everyone inside the circle is struck and thrown out of it, and the ground shakes. Then it hangs
 * low and limp over the circle ({@link #HANG}), its bells at head height, the window to strike back, and rises again.
 * It is the answer to a player who hides under the crown, and its big slow blow on whoever's turn it is; stepping out
 * of the circle is the counter, and jumping is not. Its clip ({@code drop}) keeps the same clock. Server side.
 */
final class TollingRingDrop {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    static final String CLIP = "drop";
    /** Ticks from the cue: over the mark, the fall begins, it lands, it starts to rise, it is back up. */
    static final int GLIDE = 20;
    static final int FALL = 30;
    static final int IMPACT = 36;
    static final int HANG = 45;
    static final int RISE = 20;
    static final int LENGTH = IMPACT + HANG + RISE;
    /** The circle it lands on, blocks: the crown's own footprint. */
    static final double RADIUS = 3.2;
    /** A struck player's share of their health. */
    private static final float SHARE = 0.3F;
    /** Its feet over the ground through the hang: the bells' lips at head height. */
    static final double LOW = 0.4;

    private final TollingRingEntity ring;
    /** Ticks since the cue, or -1 with no drop on. */
    private int t = -1;
    private Vec3 from = Vec3.ZERO;
    private Vec3 mark = Vec3.ZERO;
    private double hover;

    TollingRingDrop(TollingRingEntity ring) {
        this.ring = ring;
    }

    /** Whether a drop is playing, from its cue until it is back up. */
    boolean busy() {
        return t >= 0;
    }

    /** Whether its circle is still being drawn: nothing else asks a player to dodge meanwhile. */
    boolean telling() {
        return t >= 0 && t < IMPACT;
    }

    /** Whether it hangs low after landing: hits on it count, and its bells are in reach. */
    boolean hanging() {
        return t >= IMPACT && t < IMPACT + HANG;
    }

    /**
     * Marks {@code target}'s spot and winds up the drop onto it, unless the attack director has no room for the tell.
     * The Ring sets off from wherever it is (hovering, or low after another move).
     */
    boolean start(ServerLevel level, LivingEntity target) {
        if (ring.revealing() || !ring.director().admit(target.getUUID(), level.getGameTime(), IMPACT)) return false;
        from = ring.position();
        mark = target.position();
        hover = mark.y + TollingRingEntity.HOVER;
        t = 0;
        ring.cue(TollingRingEntity.DROP_EVENT, CLIP);
        ring.windup(IMPACT, new GroundMark(mark, RADIUS, FX.get("strike")), () -> land(level));
        ring.playSound(SoundEvents.BELL_BLOCK, 4.0F, 0.45F); // the toll that warns of it: a lower note than a toll's
        return true;
    }

    /** Cut off (a phase, a new link, death): the Ring's own flight takes it from where it is. */
    void stop() {
        t = -1;
    }

    /** It lingers on the ground longer (a string read clean leaves it dazed). */
    void linger(int ticks) {
        if (t >= IMPACT) t = Math.max(IMPACT, t - ticks);
    }

    /** Server, each tick of the fight: carries the Ring along the drop. False when no drop carries it. */
    boolean fly() {
        if (t < 0) return false;
        if (++t > LENGTH) {
            t = -1;
            return false;
        }
        Vec3 over = new Vec3(mark.x, hover, mark.z);
        Vec3 at;
        if (t <= GLIDE) {
            double u = smooth(t / (double) GLIDE);
            at = new Vec3(Mth.lerp(u, from.x, over.x), Mth.lerp(u, from.y, over.y), Mth.lerp(u, from.z, over.z));
        } else if (t <= FALL) {
            at = over;
        } else if (t < IMPACT) { // gathering speed, on the ground the tick before it lands
            double u = (t - FALL) / (double) (IMPACT - 1 - FALL);
            at = new Vec3(mark.x, hover - (hover - mark.y) * Math.min(1.0, u * u), mark.z);
        } else if (t < IMPACT + HANG) {
            at = new Vec3(mark.x, mark.y + LOW * smooth((t - IMPACT) / 6.0), mark.z);
        } else {
            double u = smooth((t - IMPACT - HANG) / (double) RISE);
            at = new Vec3(mark.x, Mth.lerp(u, mark.y + LOW, hover), mark.z);
        }
        ring.carryTo(at);
        return true;
    }

    /** It lands: everyone in the circle is struck and thrown out of it, the ground shakes, the bells ring out. */
    private void land(ServerLevel level) {
        if (t < 0) return; // cut off before it fell
        Player first = null;
        AABB circle = new AABB(mark, mark).inflate(RADIUS, 1.0, RADIUS).expandTowards(0.0, 2.5, 0.0);
        for (Player p : level.getEntitiesOfClass(Player.class, circle, p -> p.isAlive() && !p.isCreative()
                && !p.isSpectator() && Mth.square(p.getX() - mark.x) + Mth.square(p.getZ() - mark.z) <= RADIUS * RADIUS)) {
            if (!p.hurt(TollingRingNotes.damage(ring, "tolling_ring_drop"), p.getMaxHealth() * SHARE)) continue;
            Vec3 out = new Vec3(p.getX() - mark.x, 0.0, p.getZ() - mark.z);
            Vec3 push = (out.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : out.normalize()).scale(1.1);
            p.push(push.x, 0.45, push.z);
            p.hurtMarked = true;
            ring.drewBlood(p);
            if (first == null) first = p;
        }
        BossImpact.shake(level, mark, 22.0, 0.65F, 16);
        BossImpact.hitStop(ring, first, first != null ? 4 : 2);
        int points = 28;
        for (int i = 0; i < points; i++) { // the circle's edge bursts where the crown came down
            double a = i * Mth.TWO_PI / points;
            level.sendParticles(FX.get("peal"), mark.x + Math.cos(a) * RADIUS, mark.y + 0.2, mark.z + Math.sin(a) * RADIUS,
                    1, 0.05, 0.05, 0.05, 0.02);
        }
        level.sendParticles(FX.get("dust"), mark.x, mark.y + 0.3, mark.z, 18, RADIUS * 0.5, 0.1, RADIUS * 0.5, 0.03);
        level.sendParticles(FX.get("flake"), mark.x, mark.y + 1.0, mark.z, 20, 1.5, 0.6, 1.5, 0.05);
        BossSound.play(level, mark, "boss.tolling_ring.drop_iron", 2.5F, 0.5F);
        level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 4.0F, 0.6F);
        level.playSound(null, mark.x, mark.y, mark.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8F, 0.7F);
    }

    private static double smooth(double x) {
        x = Mth.clamp(x, 0.0, 1.0);
        return x * x * (3.0 - 2.0 * x);
    }
}
