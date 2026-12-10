package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * The Gale Orrery's low pass (docs/bosses/08-gale-orrery.md, Low pass; Ian, 2026-12-03: fights that don't feel flat):
 * its gap-closer and its answer to whoever keeps a few blocks off. A lane is marked on the ground from under it,
 * through where they stand and on past them ({@link GroundLane}, its bar running out to the far end as the run comes);
 * it rears and draws back up the lane through the {@link #TELL}, then pitches nose down and runs the lane low, its ring
 * and bob through head height, striking everyone it passes and throwing them out of the lane. At the far end it flares
 * out to brake and hangs low a moment, the window to strike back, before its course takes it up again. Step out of the
 * lane; jumping does not clear it. Its clip ({@code pass}) keeps the same clock. Server side.
 */
final class OrreryPass {
    /** The Orrery's own particles (boss_particles/gale_orrery.json). */
    private static final BossParticles.Set FX = BossParticles.of("gale_orrery");
    /** Ticks from the cue: the run starts (1.5 s), ends at the lane's far end (2.2 s), and the clip ends. */
    static final int TELL = 30;
    static final int END = 44;
    static final int LENGTH = 56;
    /** Nearer than this it sweeps instead; the lane runs this far past its partner, and no longer than LONGEST. */
    static final double MIN_RANGE = 6.0;
    private static final double PAST = 5.0;
    static final double LONGEST = 24.0;
    /** How far either side of the lane it strikes. */
    private static final double HALF = 1.75;
    /** Its feet over the ground on the run, and how far it draws back and up through the tell. */
    private static final double RUN = 1.25;
    private static final double DRAW = 1.5;
    private static final double REAR = 0.8;
    private static final float SHARE = 0.8F;
    /** Ticks it hangs low at the far end once the clip is done. */
    private static final int HANG = 20;

    private final GaleOrreryEntity orrery;
    private int t = -1;
    private Vec3 from = Vec3.ZERO;
    private Vec3 a = Vec3.ZERO;
    private Vec3 c = Vec3.ZERO;
    private Vec3 dir = Vec3.ZERO;
    private final Set<UUID> struck = new HashSet<>();

    OrreryPass(GaleOrreryEntity orrery) {
        this.orrery = orrery;
    }

    boolean busy() {
        return t >= 0;
    }

    void stop() {
        t = -1;
    }

    /** Marks a lane from under it through {@code target} and winds up the pass, unless the director has no room. */
    boolean start(ServerLevel level, LivingEntity target) {
        if (orrery.revealing()) return false;
        Vec3 ground = orrery.course().ground();
        Vec3 run = new Vec3(target.getX() - ground.x, 0.0, target.getZ() - ground.z);
        double d = run.length();
        if (d < MIN_RANGE - 1.0) return false;
        if (!orrery.director().admit(target.getUUID(), level.getGameTime(), TELL + 6)) return false;
        dir = run.scale(1.0 / d);
        a = ground;
        c = ground.add(dir.scale(Math.min(LONGEST, d + PAST)));
        from = orrery.position();
        struck.clear();
        t = 0;
        orrery.turnTo(target.position());
        orrery.cue(GaleOrreryEntity.PASS_CUE);
        orrery.windup(TELL, new GroundLane(a, c, HALF, FX.get("tell")), () -> {});
        return true;
    }

    /** Server, each tick of the fight: carries it along the pass and strikes whoever the run meets. True while it does. */
    boolean fly(ServerLevel level) {
        if (t < 0) return false;
        if (++t > LENGTH) {
            t = -1;
            orrery.course().settle(HANG);
            return false;
        }
        Vec3 drawn = from.subtract(dir.scale(DRAW)).add(0.0, REAR, 0.0);
        Vec3 at;
        if (t <= TELL) { // it rears and draws back up the lane, and holds there
            at = from.lerp(drawn, smooth(t / (double) (TELL - 6)));
        } else if (t <= END) { // nose down, low by a third of the run, then skimming the lane to its end
            double u = (t - TELL) / (double) (END - TELL);
            Vec3 flat = drawn.lerp(new Vec3(c.x, drawn.y, c.z), smooth(u));
            at = new Vec3(flat.x, Mth.lerp(smooth(u / 0.35), drawn.y, c.y + RUN), flat.z);
            strike(level, at);
            level.sendParticles(FX.get("gale"), at.x, at.y + 1.5, at.z, 0, -dir.x, 0.02, -dir.z, 0.6);
        } else {
            at = new Vec3(c.x, c.y + RUN, c.z);
            if (t == END + 1) {
                BossImpact.shake(level, at, 12.0, 0.3F, 10);
                orrery.playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2.5F, 0.8F);
            }
        }
        orrery.carryTo(at);
        return true;
    }

    /** The run: everyone near the lane within reach of its body is struck once and thrown out to their side. */
    private void strike(ServerLevel level, Vec3 at) {
        if (at.y > c.y + RUN + 2.0) return; // still coming down
        float damage = (float) orrery.getAttributeValue(Attributes.ATTACK_DAMAGE) * SHARE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, orrery.getBoundingBox().inflate(HALF, 2.0, HALF),
                e -> orrery.canStrike(e) && !struck.contains(e.getUUID())
                        && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= HALF * HALF * 2.0
                        && e.getY() < at.y + 3.5)) {
            struck.add(e.getUUID());
            if (!e.hurt(BossDamage.blow(orrery, "gale_orrery_pass"), damage)) continue;
            Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
            double s = Math.signum((e.getX() - at.x) * side.x + (e.getZ() - at.z) * side.z);
            Vec3 push = side.scale(s == 0.0 ? 1.0 : s).add(dir.scale(0.5)).normalize().scale(1.1);
            e.push(push.x, 0.4, push.z);
            e.hurtMarked = true;
            orrery.drewBlood(e);
            BossImpact.shake(level, e.position(), 10.0, 0.4F, 10);
            BossImpact.hitStop(orrery, e, 3);
            level.sendParticles(FX.get("filings"), e.getX(), e.getY() + 1.0, e.getZ(), 10, 0.3, 0.4, 0.3, 0.15);
        }
    }

    private static double smooth(double x) {
        x = Mth.clamp(x, 0.0, 1.0);
        return x * x * (3.0 - 2.0 * x);
    }
}
