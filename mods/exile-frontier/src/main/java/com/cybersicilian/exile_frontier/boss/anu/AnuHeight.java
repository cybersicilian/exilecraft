package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.boss.anu.AnuRig.Act;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Anu's height rule (docs/bosses/27-anu.md § Summon and arena, #3099): he floats, so a tower is no refuge.
 *
 * <p><b>He rises</b> to stand level with whoever he is after when they stand on something more than {@link #STEP}
 * blocks over the hall's floor, up to {@link #MOST} blocks, and comes down again when they do. Aloft he drifts toward
 * them, since he has no floor to walk on.
 *
 * <p><b>A tower over {@link #TOWER} blocks is struck down</b>: every {@link #BOLT_EVERY} ticks his Sun Bolt, with its
 * own tell, breaks the block under the feet of a player who stands that high, until they stand no higher than
 * {@link #TOWER}. Only what was put there breaks: never soul sand or soil, bone (the hall's rib pillars), or anything
 * a wither could not break.
 * That reading is for a fight away from a hall; in the Weighing Hall what was put there is a fight block, one a player
 * set in this fight ({@link AnuGuard}).
 */
final class AnuHeight {
    /** A rise he steps over on foot, the most he floats up, and the tower height his bolt takes down, in blocks. */
    static final double STEP = 1.5, MOST = 10.0, TOWER = 4.0;
    /** Blocks a tick he climbs or sinks, and drifts toward his target while aloft. */
    private static final double CLIMB = 0.12, DRIFT = 0.1;
    private static final double NEAR = 5.0;
    static final int BOLT_EVERY = 50;

    private final AnuEntity anu;
    /** The floor he last stood on, and how far over it he floats now. */
    private double floor = Double.NaN;
    private double lift;
    private int boltIn = BOLT_EVERY;

    AnuHeight(AnuEntity anu) {
        this.anu = anu;
    }

    /** Whether he floats over the floor now (he drifts, and does not walk). */
    boolean aloft() {
        return lift > 0.0;
    }

    /** How far over the floor he floats, for a test. */
    double lift() {
        return lift;
    }

    /** Back on the floor at once: a reset, a load, his death. */
    void land() {
        lift = 0.0;
        anu.setNoGravity(false);
    }

    /** Server, each tick: he rises to his target's height or sinks back, and bolts a tower out from under them. */
    void tick(ServerLevel level, @Nullable LivingEntity target) {
        if (lift <= 0.0 && anu.onGround()) floor = anu.getY();
        if (Double.isNaN(floor)) return;
        double up = target != null && target.isAlive() && target.onGround() ? target.getY() - floor : 0.0;
        double want = up > STEP ? Math.min(MOST, up) : 0.0;
        if (target != null && !target.onGround() && lift > 0.0) want = lift; // mid-jump: he holds his height
        if (!anu.windingUp() && want != lift) {
            double next = want > lift ? Math.min(want, lift + CLIMB) : Math.max(want, lift - CLIMB);
            double dy = floor + next - anu.getY();
            if (dy <= 0.0 || level.noCollision(anu, anu.getBoundingBox().move(0.0, dy, 0.0))) { // a ceiling stops him
                lift = next;
                anu.setPos(anu.getX(), floor + lift, anu.getZ());
            }
        }
        if (lift > 0.0) {
            anu.setNoGravity(true);
            Vec3 v = anu.getDeltaMovement();
            anu.setDeltaMovement(v.x, 0.0, v.z);
            anu.fallDistance = 0.0F;
        } else {
            anu.setNoGravity(false);
        }
        if (target != null && up > TOWER) strikeTower(level, target);
        else boltIn = BOLT_EVERY;
    }

    /** Aloft, he drifts toward {@code target} until he is as near as he walks to. */
    void drift(ServerLevel level, LivingEntity target) {
        if (anu.windingUp()) return;
        Vec3 to = new Vec3(target.getX() - anu.getX(), 0.0, target.getZ() - anu.getZ());
        if (to.lengthSqr() <= NEAR * NEAR) return;
        Vec3 step = to.normalize().scale(DRIFT);
        if (level.noCollision(anu, anu.getBoundingBox().move(step))) {
            anu.setPos(anu.getX() + step.x, anu.getY(), anu.getZ() + step.z);
        }
    }

    /** The Sun Bolt, on the block under a towered player's feet: the bolt's own tell, then the block is gone. */
    private void strikeTower(ServerLevel level, LivingEntity target) {
        if (--boltIn > 0 || anu.busy()) return;
        BlockPos under = BlockPos.containing(target.getX(), target.getY() - 0.2, target.getZ());
        if (!placed(level, under)) return;
        if (!anu.director().admit(target.getUUID(), level.getGameTime(), AnuRig.BOLT_TELL)) return;
        boltIn = BOLT_EVERY;
        anu.face(target.position());
        anu.act(Act.BOLT_WINDUP);
        anu.windUp(AnuRig.BOLT_TELL, null, () -> {
            Vec3 from = anu.discAt();
            Vec3 to = Vec3.atCenterOf(under);
            Vec3 line = to.subtract(from);
            int n = Math.max(2, (int) (line.length() * 3.0));
            for (int i = 0; i <= n; i++) {
                Vec3 at = from.add(line.scale(i / (double) n));
                level.sendParticles(AnuRig.fx(AnuRig.P_BOLT), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
            }
            level.playSound(null, to.x, to.y, to.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.2F, 1.8F);
            if (placed(level, under)) level.destroyBlock(under, true);
        });
    }

    /** Whether the block at {@code pos} is one a player put there: a fight block in his hall, else read off the block. */
    private boolean placed(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (anu.hall() != null) return !state.isAir() && anu.guard().placed(pos);
        return !state.isAir() && state.getDestroySpeed(level, pos) >= 0.0F && !state.is(BlockTags.WITHER_IMMUNE)
                && !state.is(Blocks.SOUL_SAND) && !state.is(Blocks.SOUL_SOIL) && !state.is(Blocks.BONE_BLOCK);
    }
}
