package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.Leap;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.consort.ConsortRig.Act;
import com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.Blow;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The swallow and the cradle, the Gleam Consort's verb (docs/bosses/12-gleam-consort.md § Phase 1, Swallow and Digest;
 * #3147): <b>cut your friend out</b>.
 * <ul>
 *   <li><b>Swallow</b> (a major): it settles, doors open, and a strip 4 wide and 7 long shimmers ahead (30 ticks, its
 *   facing locked at 20); it lunges the strip in 6 ticks. The nearest player in it is swallowed; anyone else it meets
 *   takes its touch and is pushed aside.</li>
 *   <li><b>Digest</b>: the captive hangs in the clear skirt and takes 3% a second, shielded from its other blows. It
 *   sinks and turns 2° a tick toward whoever hurts the cradle most. The cradle is {@link #CRADLE} of its health, taken
 *   from its own pool: front hits (the front 120°) count double, the captive's own count 1.5×, and from outside the
 *   front it takes 75% less. Cut out within {@link #QUICK} ticks and it <b>shatters</b>: {@link #OPEN} ticks open,
 *   no blows, +50% taken. At {@link #DIGEST} ticks it spits them toward the rim (8%) and heals 3%.</li>
 * </ul>
 * After any release the freed player has the director's grace. A swallow can't kill a player who began it above 35%.
 * Not yet (#3147's remainder): the fans it throws while burdened, gleamlets clinging to the cradle in phase 2.
 */
final class ConsortSwallow {
    static final int TELL = 30, FACE_LOCK = 20, LUNGE = 6, DIGEST = 160, QUICK = 100, OPEN = 60, BITE_EVERY = 20;
    static final double STRIP_HALF = 2.0, STRIP_LONG = 7.0, FRONT = 60.0;
    static final float CRADLE = 0.03F, FRONT_COUNT = 2.0F, CAPTIVE_COUNT = 1.5F, SIDE_TAKEN = 0.25F, OPEN_TAKEN = 1.5F,
            BITE = 0.086F, SPIT = 0.23F, HEAL = 0.03F, SAFE_ABOVE = 0.35F;
    private static final float TURN = 2.0F;

    private final GleamConsortEntity consort;
    private @Nullable UUID captive;
    private int held, open;
    private float cut;
    private boolean spared;
    private final Map<UUID, Float> cutters = new HashMap<>();
    /** Hollow's mark (#3147): whoever cut the most in the last cut-out is swallowed next, down a longer strip. */
    private @Nullable UUID marked;
    /** While burdened it fans at its top cutter each {@link #FAN_EVERY} ticks, first at {@link #FAN_FIRST}. */
    static final int FAN_EVERY = 60, FAN_FIRST = 30;
    static final double MARK_LONGER = 2.0;

    ConsortSwallow(GleamConsortEntity consort) {
        this.consort = consort;
    }

    boolean burdened() {
        return captive != null;
    }

    /** Shattered open after a quick cut: no blows. */
    boolean shattered() {
        return open > 0;
    }

    boolean holds(Entity e) {
        return captive != null && captive.equals(e.getUUID());
    }

    // ---- the swallow ----

    boolean start(ServerLevel level, LivingEntity target) {
        long now = level.getGameTime();
        if (!consort.director().admit(target.getUUID(), now, TELL + LUNGE)) return false;
        consort.face(target.position());
        Vec3 fwd = Vec3.directionFromRotation(0.0F, consort.getYRot()).multiply(1.0, 0.0, 1.0).normalize();
        double reach = STRIP_LONG + (target.getUUID().equals(marked) ? MARK_LONGER : 0.0);
        Vec3 from = consort.position(), to = from.add(fwd.scale(reach));
        consort.act(Act.SWALLOW_TELL);
        ConsortRig.sound(level, from, ConsortRig.S_CHIME_CHARGE, 2.0F, 0.8F);
        consort.windUp(FACE_LOCK, null, () -> ConsortRig.sound(level, consort.position(), ConsortRig.S_CHIME_LOCK, 2.0F, 1.0F));
        consort.windUp(TELL, new GroundLane(from, to, STRIP_HALF, ConsortRig.WHITE), () -> {
            consort.act(Act.GULP);
            consort.fly(new Leap(from, to, LUNGE, 0.0), () -> gulp(level, from, fwd, reach));
        });
        return true;
    }

    /** Down the strip: the nearest player in it is swallowed, the rest are pushed aside. */
    private void gulp(ServerLevel level, Vec3 from, Vec3 fwd, double reach) {
        Player taken = null;
        double best = Double.MAX_VALUE;
        for (Player p : consort.players(reach + 4.0)) {
            Vec3 o = p.position().subtract(from);
            double along = o.x * fwd.x + o.z * fwd.z, side = o.x * -fwd.z + o.z * fwd.x;
            if (along < -1.0 || along > reach + 1.0 || Math.abs(side) > STRIP_HALF || Math.abs(o.y) > 3.0) continue;
            double d = p.distanceToSqr(consort);
            if (d < best) {
                if (taken != null) shove(taken, fwd, from);
                best = d;
                taken = p;
            } else {
                shove(p, fwd, from);
            }
        }
        if (taken == null) return;
        captive = taken.getUUID();
        if (captive.equals(marked)) marked = null; // the mark is paid
        consort.setState(GleamConsortEntity.State.BURDENED);
        held = 0;
        cut = 0.0F;
        cutters.clear();
        spared = taken.getHealth() > taken.getMaxHealth() * SAFE_ABOVE;
        ConsortRig.sound(level, consort.position(), ConsortRig.S_PLUNGE_LAND, 2.0F, 1.4F);
    }

    private void shove(Player p, Vec3 fwd, Vec3 from) {
        if (!consort.strike(p, Blow.TOUCH, ConsortAttacks.TOUCH, 0.0)) return;
        Vec3 o = p.position().subtract(from);
        double side = Math.signum(o.x * -fwd.z + o.z * fwd.x);
        if (side == 0.0) side = 1.0;
        p.knockback(1.2, fwd.z * side, -fwd.x * side);
        p.hurtMarked = true;
    }

    // ---- the cradle ----

    void tick(ServerLevel level) {
        if (open > 0) open--;
        tickMark(level);
        if (captive == null) return;
        Player p = level.getPlayerByUUID(captive);
        if (p == null || !p.isAlive() || consort.isDeadOrDying()) {
            captive = null;
            consort.setState(GleamConsortEntity.State.DRIFT);
            return;
        }
        held++;
        Vec3 core = consort.position().add(0.0, 1.0, 0.0);
        p.teleportTo(core.x, core.y, core.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0.0F;
        Player cutter = topCutter(level);
        if (cutter != null) {
            float want = (float) (Mth.atan2(cutter.getZ() - consort.getZ(), cutter.getX() - consort.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            float yaw = Mth.approachDegrees(consort.getYRot(), want, TURN);
            consort.setYRot(yaw);
            consort.setYBodyRot(yaw);
        }
        if (held % BITE_EVERY == 0 && !(spared && p.getHealth() <= consort.damage(BITE) + 1.0F)) {
            consort.strike(p, Blow.DIGEST, BITE, 0.0);
        }
        if (held % FAN_EVERY == FAN_FIRST && cutter != null) consort.attacks().burdenedFan(level, cutter);
        if (held >= DIGEST) spit(level, p);
    }

    /** Hollow's mark, or null: the next swallow's target wherever they stand. */
    @Nullable Player mark(ServerLevel level) {
        Player p = marked == null ? null : level.getPlayerByUUID(marked);
        if (p == null || !p.isAlive()) marked = null;
        return marked == null ? null : p;
    }

    /** The mark is always shown: a ring of gleam motes circles the marked player, for everyone to see. */
    private void tickMark(ServerLevel level) {
        Player p = mark(level);
        if (p == null || consort.tickCount % 2 != 0) return;
        double a = consort.tickCount * 0.3;
        for (int i = 0; i < 2; i++) {
            double b = a + Math.PI * i;
            level.sendParticles(ConsortRig.fx(ConsortRig.P_MOTE), p.getX() + Math.cos(b) * 0.9, p.getY() + 1.0,
                    p.getZ() + Math.sin(b) * 0.9, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private @Nullable Player topCutter(ServerLevel level) {
        UUID best = null;
        float most = 0.0F;
        for (Map.Entry<UUID, Float> e : cutters.entrySet()) {
            if (e.getValue() > most) {
                most = e.getValue();
                best = e.getKey();
            }
        }
        return best == null ? null : level.getPlayerByUUID(best);
    }

    /**
     * A blow on it while burdened: what it actually takes (75% less from outside its front), and the cut it puts in the
     * cradle (double from the front, half again from the captive). Shattered, it takes half again.
     */
    float taken(DamageSource source, float amount) {
        if (open > 0) return amount * OPEN_TAKEN;
        if (captive == null) return amount;
        Entity by = source.getEntity();
        boolean front = by != null && inFront(by.position());
        float take = front || holds(by) ? amount : amount * SIDE_TAKEN;
        float count = take * (holds(by) ? CAPTIVE_COUNT : front ? FRONT_COUNT : 1.0F);
        // Each gleamlet clinging to the cradle (three at most) takes a quarter off the cut: clear them first.
        if (consort.level() instanceof ServerLevel here) count *= 1.0F - 0.25F * GleamletEntity.clinging(here, consort);
        if (by != null) cutters.merge(by.getUUID(), count, Float::sum);
        cut += count;
        if (cut >= consort.getMaxHealth() * CRADLE && consort.level() instanceof ServerLevel level) cutOut(level);
        return take;
    }

    private boolean inFront(Vec3 at) {
        Vec3 fwd = Vec3.directionFromRotation(0.0F, consort.getYRot());
        Vec3 o = at.subtract(consort.position()).multiply(1.0, 0.0, 1.0);
        if (o.lengthSqr() < 1.0E-4) return true;
        return o.normalize().dot(fwd) >= Math.cos(Math.toRadians(FRONT));
    }

    /** Carved out: the captive drops free; a quick cut shatters it open. */
    private void cutOut(ServerLevel level) {
        Player p = captive == null ? null : level.getPlayerByUUID(captive);
        boolean quick = held < QUICK;
        Player top = topCutter(level);
        if (top != null && Resonance.hollow(level.getServer())) marked = top.getUUID(); // free a captive and you're next
        free(level, p);
        consort.act(Act.SHATTER);
        ConsortRig.sound(level, consort.position(), ConsortRig.S_SHARD_FIRE, 3.0F, 0.7F);
        if (quick) {
            open = OPEN;
            consort.windUp(OPEN, null, () -> {});
        }
    }

    /** Digested through: spat toward the rim for 8%, and it heals 3%. */
    private void spit(ServerLevel level, Player p) {
        consort.act(Act.SPIT);
        free(level, p);
        Vec3 out = p.position().subtract(consort.bed()).multiply(1.0, 0.0, 1.0);
        Vec3 dir = out.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0.0F, consort.getYRot()) : out.normalize();
        p.setDeltaMovement(dir.scale(1.2).add(0.0, 0.6, 0.0));
        p.hurtMarked = true;
        consort.strike(p, Blow.SPIT, SPIT, 0.0);
        consort.heal(consort.getMaxHealth() * HEAL);
    }

    /** Lets the captive go (the Veil, a reset, death): with grace, no spit. */
    void forget() {
        marked = null;
    }

    void release(ServerLevel level) {
        if (captive != null) free(level, level.getPlayerByUUID(captive));
        open = 0;
    }

    private void free(ServerLevel level, @Nullable Player p) {
        captive = null;
        cutters.clear();
        consort.setState(GleamConsortEntity.State.DRIFT);
        if (p == null) return;
        Vec3 front = consort.position().add(Vec3.directionFromRotation(0.0F, consort.getYRot()).scale(2.5));
        p.teleportTo(front.x, front.y, front.z);
        consort.director().grace(p.getUUID(), level.getGameTime());
    }
}
