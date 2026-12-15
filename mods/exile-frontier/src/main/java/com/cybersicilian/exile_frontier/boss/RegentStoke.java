package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Slag Regent's Stoke as the plan has it (docs/bosses/07-slag-regent.md, #3095): when its draught says to stoke
 * (the bellow, {@code Draught.STOKE_TELL}), it walks to the choked stack it called, ignoring everyone on the way,
 * slams whoever stands at the damper when it arrives, and wrenches the damper open over {@link #WRENCH} ticks, standing
 * still. The walk is the time to shut the other dampers; the wrench is a free window to hit it. Fallen, it can't walk
 * there, and the stack blows open at its call as it used to.
 *
 * <p>It also keeps the Hollow counter: it remembers which damper was shut first in the last cycle (gutter to gutter),
 * and in a Hollow world the next time that damper shuts it flings it open from where it stands, a ring of soot on the
 * stack showing what it learned. Change the order and it learns nothing.
 */
final class RegentStoke {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final String CLIP = "stoke_wrench";
    /** Ticks it wrenches at the damper before it bangs open (the clip's mark). */
    static final int WRENCH = 30;
    /** The Hollow fling's tell, cue to the damper banging open. */
    static final int FLING_TELL = 24;
    /** It gives up walking after this long and wrenches from where it got to (a stack walled off from it). */
    private static final int WALK_LIMIT = 240;
    /** How near the stack's foot it wrenches from, and how near the foot a player is "at the damper". */
    private static final double ARRIVE = 4.0;
    private static final double AT_DAMPER = 3.5;

    private final SlagRegentEntity regent;
    /** The damper it is on its way to, or wrenching at; null with no stoke on. */
    private @Nullable BlockPos vent;
    private int walked;
    private boolean slammed;
    private boolean wrenching;
    /** The flues that drew at the last tick, to see one shut. */
    private int before = RegentFlues.ALL_OPEN;
    /** The damper shut first this cycle, the one shut first last cycle (what it learned), each a vent's index or -1. */
    private int firstShut = -1;
    private int learned = -1;
    /** Hollow: the learned damper it means to fling open, once it is free to. */
    private @Nullable BlockPos answer;
    private boolean answered;

    RegentStoke(SlagRegentEntity regent) {
        this.regent = regent;
    }

    /** Whether it is on a stoke: walking to a damper or wrenching at it. Nothing else of its own starts meanwhile. */
    boolean busy() {
        return vent != null;
    }

    /** The damper it learned (its index among the flues), for a test; -1 for none. */
    int learned() {
        return learned;
    }

    /** The stoke is called: it sets off for {@code target}. Fallen, the stack blows open at its call instead. */
    void begin(ServerLevel level, BlockPos target) {
        if (regent.gait().prone()) {
            RegentFlues.blowOpen(level, target);
            return;
        }
        vent = target;
        walked = 0;
        slammed = false;
        wrenching = false;
    }

    /** Server, each tick of the fight: the walk, the slam at the damper and the wrench. True while the stoke is on. */
    boolean tick(ServerLevel level) {
        if (vent == null) return false;
        if (wrenching) {
            if (regent.windingUp()) return true;
            vent = null; // the wrench was called off (it fell mid-wrench): the damper stays as it is
            wrenching = false;
            return false;
        }
        if (RegentFlues.draws(level, vent)) { // someone opened it, or a backdraft did: nothing to wrench
            vent = null;
            regent.getNavigation().stop();
            return false;
        }
        if (regent.windingUp()) return true; // its slam at the damper is still coming down
        Vec3 foot = Vec3.atBottomCenterOf(vent.below(RegentFlues.HEIGHT));
        double d = Math.hypot(foot.x - regent.getX(), foot.z - regent.getZ());
        if (d > ARRIVE && walked < WALK_LIMIT) {
            if (walked++ % 10 == 0) regent.getNavigation().moveTo(foot.x, foot.y, foot.z, regent.phase() == 1 ? 1.25 : 1.0);
            if (level.getGameTime() % 4 == 0) { // the damper it wants glows
                level.sendParticles(FX.get("slagfire"), vent.getX() + 0.5, vent.getY() + 0.4, vent.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.0);
            }
            return true;
        }
        regent.getNavigation().stop();
        if (!slammed) {
            slammed = true;
            Player there = atDamper(level, foot);
            if (there != null) {
                face(there.getX(), there.getZ());
                if (regent.doHurtTarget(there)) return true; // the slam first; the wrench once it has landed
            }
        }
        face(foot.x, foot.z);
        BlockPos target = vent;
        wrenching = true;
        regent.cue(SlagRegentEntity.WRENCH_CUE);
        regent.windup(WRENCH, () -> {
            if (!regent.stands() && !RegentFlues.draws(level, target)) RegentFlues.blowOpen(level, target);
            vent = null;
            wrenching = false;
        });
        return true;
    }

    private @Nullable Player atDamper(ServerLevel level, Vec3 foot) {
        List<Player> near = level.getEntitiesOfClass(Player.class, new AABB(foot, foot).inflate(AT_DAMPER, 4.0, AT_DAMPER),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
        Player best = null;
        for (Player p : near) {
            if (best == null || p.distanceToSqr(regent) < best.distanceToSqr(regent)) best = p;
        }
        return best;
    }

    private void face(double x, double z) {
        float yaw = (float) (Mth.atan2(z - regent.getZ(), x - regent.getX()) * Mth.RAD_TO_DEG) - 90.0F;
        regent.setYRot(yaw);
        regent.setYBodyRot(yaw);
        regent.setYHeadRot(yaw);
    }

    /**
     * Server, each tick, with the flues that draw now ({@code mask}, a bit a vent): notes the first damper shut this
     * cycle, and in a Hollow world answers the one it learned last cycle the first time it shuts.
     */
    void watch(ServerLevel level, int mask, boolean hollow) {
        List<BlockPos> vents = regent.flues().vents();
        int shut = before & ~mask;
        before = mask;
        if (shut != 0) {
            int i = Integer.numberOfTrailingZeros(shut);
            if (i < vents.size()) {
                if (firstShut < 0) firstShut = i;
                if (hollow && i == learned && !answered) {
                    answered = true;
                    answer = vents.get(i);
                }
            }
        }
        if (answer != null) {
            if (RegentFlues.draws(level, answer)) {
                answer = null; // opened some other way
            } else if (!regent.stands() && !regent.windingUp() && !regent.gait().prone()
                    && SlagRegentEntity.LIMBS.can(regent.parts(), "ladle_fling")) {
                regent.flingOpen(level, answer);
                answer = null;
            }
        }
        if (hollow && learned >= 0 && learned < vents.size() && level.getGameTime() % 10 == 0) {
            BlockPos stack = vents.get(learned); // the soot ring: what it learned, for the group to read
            for (int k = 0; k < 12; k++) {
                double a = k * Mth.TWO_PI / 12;
                level.sendParticles(FX.get("soot"), stack.getX() + 0.5 + Math.cos(a) * 1.4, stack.getY() - 1.0,
                        stack.getZ() + 0.5 + Math.sin(a) * 1.4, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }
    }

    /** A cycle ends (the backdraft bangs every damper open): it learns the damper that was shut first. */
    void cycleEnds() {
        learned = firstShut;
        firstShut = -1;
        answered = false;
        answer = null;
        before = RegentFlues.ALL_OPEN;
    }
}
