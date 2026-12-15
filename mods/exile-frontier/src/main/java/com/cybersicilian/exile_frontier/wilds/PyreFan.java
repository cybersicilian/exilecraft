package com.cybersicilian.exile_frontier.wilds;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Pyre Kite's verb (#2487): <b>fan</b>. It looks for fire within {@link #SEEK} blocks every {@link #LOOK} ticks.
 * Finding some with its target within {@link #LANE} blocks of it, it flies to the fire, settles on the far side from
 * the target and spreads its wings wide for {@link #SPREAD} ticks (the tell). Then it beats them, and the fire runs
 * along a straight lane from where it burns toward where the target stood, a block every {@link #STEP} ticks: whoever
 * is in the lane as the fire reaches them is set alight for {@link #ALIGHT} ticks, and where mobs may change the
 * world the lane is left burning.
 *
 * <p>Two answers: leave the lane, or douse the fire. If the fire it settled by goes out, before or while it beats, it
 * has nothing to fan and stops.
 */
final class PyreFan extends Goal {
    static final int LOOK = 40, SPREAD = 20, STEP = 4, ALIGHT = 80, COOLDOWN = 160, APPROACH = 120;
    static final int SEEK = 8, SEEK_HEIGHT = 3, LANE = 10;
    static final double WIDTH = 1.0;

    private final KiteEntity kite;
    private @Nullable BlockPos fire;
    private @Nullable Vec3 lane;
    private int look, spread, beat, flying, cooldown;
    private boolean settled, beating, over = true;

    PyreFan(KiteEntity kite) {
        this.kite = kite;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** The nearest fire in reach of its eye, or null. */
    @Nullable BlockPos nearestFire() {
        BlockPos at = kite.blockPosition(), best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-SEEK, -SEEK_HEIGHT, -SEEK), at.offset(SEEK, SEEK_HEIGHT, SEEK))) {
            if (!kite.level().getBlockState(pos).is(BlockTags.FIRE)) continue;
            double d = pos.distSqr(at);
            if (d < bestD) {
                bestD = d;
                best = pos.immutable();
            }
        }
        return best;
    }

    private boolean burning() {
        return fire != null && kite.level().getBlockState(fire).is(BlockTags.FIRE);
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        LivingEntity target = kite.getTarget();
        if (target == null || !target.isAlive() || ++look % (LOOK / 2) != 0) return false; // polled every other tick
        fire = nearestFire();
        return fire != null && target.position().distanceTo(Vec3.atBottomCenterOf(fire)) <= LANE;
    }

    @Override
    public boolean canContinueToUse() {
        return !over && kite.isAlive();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        settled = beating = over = false;
        flying = 0;
    }

    /** Settles by the fire at {@code by} and spreads its wings at {@code at}: the start of a fanning. The GameTests' way in. */
    void spread(BlockPos by, Vec3 at) {
        fire = by.immutable();
        Vec3 from = Vec3.atBottomCenterOf(fire), flat = new Vec3(at.x - from.x, 0.0, at.z - from.z);
        lane = flat.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        settled = true;
        beating = over = false;
        spread = SPREAD;
        beat = 0;
        kite.getNavigation().stop();
        kite.tell();
        kite.playSound(SoundEvents.PHANTOM_FLAP, 1.5F, 0.5F);
    }

    @Override
    public void tick() {
        if (!burning()) { // doused, or burnt out
            over = true;
            return;
        }
        Vec3 from = Vec3.atBottomCenterOf(fire);
        if (!settled) {
            LivingEntity target = kite.getTarget();
            if (target == null || ++flying > APPROACH) {
                over = true;
                return;
            }
            // The far side of the fire from its target, so the lane runs from it through the fire.
            Vec3 away = new Vec3(from.x - target.getX(), 0.0, from.z - target.getZ());
            Vec3 perch = from.add(away.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, -1.5) : away.normalize().scale(1.5)).add(0.0, 0.5, 0.0);
            kite.flyTo(perch, 1.2);
            if (kite.position().distanceTo(perch) <= 1.5) spread(fire, target.position());
            return;
        }
        kite.face(from.add(lane.scale(4.0)));
        kite.flyTo(kite.position(), 0.1);
        if (!beating) {
            if (--spread > 0) return;
            beating = true;
            kite.act();
        }
        if (beat % 10 == 0) kite.playSound(SoundEvents.PHANTOM_FLAP, 1.5F, 0.8F);
        if (beat % STEP == 0) drive(from, beat / STEP + 1);
        if (++beat > LANE * STEP) over = true;
    }

    /** The fire's front reaches {@code step} blocks down the lane: it burns there, and whoever stands there is alight. */
    private void drive(Vec3 from, int step) {
        Vec3 front = from.add(lane.scale(step));
        kite.puff(ParticleTypes.FLAME, front.add(0.0, 0.5, 0.0), 12, 0.4);
        for (Player p : kite.playersNear(front, WIDTH, 2.0)) p.igniteForTicks(ALIGHT);
        if (!kite.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        BlockPos at = BlockPos.containing(front);
        for (int dy = 1; dy >= -1; dy--) { // the lane follows the ground a step up or down
            BlockPos pos = at.above(dy);
            if (kite.level().getBlockState(pos).isAir() && BaseFireBlock.canBePlacedAt(kite.level(), pos, kite.getDirection())) {
                kite.level().setBlockAndUpdate(pos, BaseFireBlock.getState(kite.level(), pos));
                return;
            }
        }
    }

    @Override
    public void stop() {
        fire = null;
        lane = null;
        over = true;
        cooldown = COOLDOWN;
    }

    /** GameTests: whether its wings are spread but not yet beating, and whether the fanning is over. */
    boolean spreading() {
        return !over && settled && !beating;
    }

    boolean over() {
        return over;
    }
}
