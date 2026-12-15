package com.cybersicilian.exile_frontier.boss.tyrant;

import com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.Blow;
import com.cybersicilian.exile_frontier.boss.tyrant.TyrantRig.Act;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Dissonant's <b>Ground Fault</b> (docs/bosses/18-arc-tyrant.md § Resonance modes; #3453, not compiled). At
 * {@link #AT} of its health, in Dissonant, it comes down the throne and runs the floor as a ground arc: folded flat,
 * {@link #SPEED} blocks a tick along a spoke, out to that spire's foot and back to the hub. The spoke it will take
 * next glows bright for {@link #TELL} ticks, its note pitched up. If the spire is grounded as it arrives it is earthed
 * there for {@link #EARTHED} ticks; if not, Landfall, and it runs back. The third earthing finishes it: nothing else
 * does, since running it cannot be hurt and earthed it is not taken under its last point of health until the third.
 * Touching the arc as it runs is a live spoke's sting.
 *
 * <p>The Crown Charge, the jumps and the lashes stop for it; the Ring Main's spokes and Live Water go on.
 */
final class TyrantFault {
    static final float AT = 0.12F;
    static final int TELL = 25, EARTHED = 100, EARTHINGS = 3, GAP = 20, FOLD = 40, LAST = 20;
    static final double SPEED = 0.5, TOUCH = 1.0;

    private enum Step { NONE, GAP, TELL, OUT, DOWN, BACK }

    private final ArcTyrantEntity tyrant;
    private final Map<UUID, Long> stung = new HashMap<>();
    private Step step = Step.NONE;
    private int ticks, spoke = -1, earthings;
    private double along;
    private boolean finished;

    TyrantFault(ArcTyrantEntity tyrant) {
        this.tyrant = tyrant;
    }

    /** Ticks a run takes from the hub to a spire's foot. */
    static int runTicks() {
        return (int) Math.ceil(ArcTyrantEntity.SPIRE_RING / SPEED);
    }

    /** Whether {@code earthings} of them finish it. */
    static boolean finishes(int earthings) {
        return earthings >= EARTHINGS;
    }

    /**
     * The spoke it takes next: the spire nearest the hunted ({@code order}, nearest first) that is not the one it ran
     * last, so no lineman is asked for the same breaker twice running.
     */
    static int next(int[] order, int last) {
        for (int i : order) if (i != last) return i;
        return order.length == 0 ? 0 : order[0];
    }

    boolean active() {
        return step != Step.NONE;
    }

    /** Running the floor (not lying earthed): nothing hurts it. */
    boolean running() {
        return active() && step != Step.DOWN;
    }

    /** Lying earthed in the fault, before the third earthing: it is not taken under its last point of health. */
    boolean spared() {
        return active() && !finished;
    }

    int earthings() {
        return earthings;
    }

    /** It folds and comes down the throne. */
    void begin(ServerLevel level) {
        if (active()) return;
        Vec3 hub = tyrant.centre();
        step = Step.GAP;
        ticks = FOLD;
        spoke = -1;
        earthings = 0;
        finished = false;
        tyrant.setState(0);
        tyrant.spin(TyrantRig.SPIN_NONE);
        tyrant.setPos(hub.x, hub.y, hub.z);
        tyrant.act(Act.GROUND_FAULT);
        TyrantRig.sound(level, hub, TyrantRig.S_FAULT, 5.0F, 0.7F);
    }

    void tick(ServerLevel level) {
        if (!active()) return;
        Vec3 hub = tyrant.centre();
        switch (step) {
            case GAP -> {
                if (--ticks <= 0) pick(level);
            }
            case TELL -> {
                if (ticks % 2 == 0) glow(level, hub);
                if (--ticks <= 0) {
                    step = Step.OUT;
                    along = 0.0;
                    tyrant.act(Act.GROUND_FAULT);
                    TyrantRig.sound(level, hub, TyrantRig.S_FAULT, 4.0F, 1.2F);
                }
            }
            case OUT -> {
                along += SPEED;
                run(level, hub, true);
                if (along >= ArcTyrantEntity.SPIRE_RING - 1.0) arrive(level);
            }
            case DOWN -> {
                if (--ticks > 0) return;
                if (finishes(earthings)) {
                    finish(level);
                    return;
                }
                tyrant.setState(0);
                tyrant.act(Act.GROUND_FAULT);
                step = Step.BACK;
            }
            case BACK -> {
                along -= SPEED;
                run(level, hub, false);
                if (along <= 0.0) {
                    step = Step.GAP;
                    ticks = GAP;
                }
            }
            default -> {
            }
        }
    }

    private void pick(ServerLevel level) {
        Player hunted = tyrant.hunted();
        Vec3 at = hunted == null ? tyrant.position() : hunted.position();
        Integer[] byNear = new Integer[ArcTyrantEntity.SPIRES];
        for (int i = 0; i < byNear.length; i++) byNear[i] = i;
        java.util.Arrays.sort(byNear, java.util.Comparator.comparingDouble((Integer i) -> tyrant.foot(i).distanceToSqr(at.x, tyrant.foot(i).y, at.z)));
        int[] order = new int[byNear.length];
        for (int i = 0; i < order.length; i++) order[i] = byNear[i];
        spoke = next(order, spoke);
        step = Step.TELL;
        ticks = TELL;
        TyrantRig.sound(level, tyrant.foot(spoke), TyrantRig.S_SPOKE_RISE, 4.0F, 1.6F);
    }

    private Vec3 dir() {
        double a = TyrantWheel.bearing(spoke);
        return new Vec3(Math.cos(a), 0.0, Math.sin(a));
    }

    /** The spoke it will take, bright from the hub to the foot. */
    private void glow(ServerLevel level, Vec3 hub) {
        Vec3 d = dir();
        for (double r = 1.0; r <= ArcTyrantEntity.SPIRE_RING - 1.0; r += 0.5) {
            level.sendParticles(TyrantRig.ARC, hub.x + d.x * r, hub.y + 0.2, hub.z + d.z * r, 1, 0.1, 0.0, 0.1, 0.0);
        }
    }

    /** One tick of the run: it is at {@link #along} on its spoke, and stings who it touches. */
    private void run(ServerLevel level, Vec3 hub, boolean out) {
        Vec3 d = dir(), at = hub.add(d.scale(Math.max(0.0, along)));
        tyrant.setPos(at.x, at.y, at.z);
        tyrant.face(at.add(out ? d : d.scale(-1.0)));
        level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), at.x, at.y + 0.4, at.z, 4, 0.4, 0.2, 0.4, 0.1);
        long now = level.getGameTime();
        for (Player p : tyrant.players(ArcTyrantEntity.PRESENT)) {
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) > TOUCH || Math.abs(p.getY() - at.y) > 2.0) continue;
            Long last = stung.get(p.getUUID());
            if (last != null && now - last < 20) continue;
            stung.put(p.getUUID(), now);
            tyrant.strike(p, Blow.SPOKE, TyrantWheel.SPOKE, at, 2.0);
        }
    }

    /** At the spire's foot: earthed if its breaker is thrown, else Landfall and the run back. */
    private void arrive(ServerLevel level) {
        Vec3 foot = tyrant.foot(spoke);
        tyrant.setSpire(spoke);
        if (!tyrant.attacks().grounded(level, spoke)) {
            tyrant.act(Act.LANDFALL);
            TyrantRig.sound(level, foot, TyrantRig.S_STROKE, 5.0F, 1.0F);
            tyrant.attacks().landfall(level, spoke);
            step = Step.BACK;
            return;
        }
        earthings++;
        step = Step.DOWN;
        ticks = finishes(earthings) ? LAST : EARTHED;
        tyrant.setState(2);
        tyrant.setPos(foot.x, foot.y, foot.z);
        tyrant.act(Act.EARTHED_FALL);
        tyrant.loseSegment();
        tyrant.linemanEarthed(level, spoke);
        TyrantRig.sound(level, foot, TyrantRig.S_GRAND_EARTH, 5.0F, 0.8F + 0.2F * earthings);
        level.sendParticles(TyrantRig.fx(TyrantRig.P_SPARK), foot.x, foot.y + 0.5, foot.z, 50, 1.0, 1.5, 1.0, 0.25);
    }

    /** The third earthing: all of it goes to ground. The kill is the lineman's who threw that breaker. */
    private void finish(ServerLevel level) {
        finished = true;
        step = Step.NONE;
        UUID by = tyrant.wheel().thrower(spoke);
        @Nullable Player lineman = by == null ? null : level.getPlayerByUUID(by);
        DamageSource source = lineman != null ? tyrant.damageSources().playerAttack(lineman) : tyrant.damageSources().genericKill();
        tyrant.hurt(source, tyrant.getMaxHealth() * 4.0F);
        if (tyrant.isAlive()) tyrant.kill();
    }

    /** The fight is over or reset. */
    void cancel() {
        if (active()) tyrant.setState(0);
        step = Step.NONE;
        spoke = -1;
        earthings = 0;
        finished = false;
        stung.clear();
    }

    void save(CompoundTag tag) {
        tag.putBoolean("Fault", active());
        tag.putInt("FaultEarthings", earthings);
    }

    /** Loaded mid-fault, it starts its next run from the hub with the earthings it had. */
    void load(CompoundTag tag) {
        if (!tag.getBoolean("Fault")) return;
        earthings = tag.getInt("FaultEarthings");
        step = Step.GAP;
        ticks = FOLD;
    }
}
