package com.cybersicilian.exile_legends.raids.roles;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A fire-thrower (docs/invasions-and-defense.md: it throws fire at flammable blocks in range): once it is near the town,
 * every {@link #EVERY} ticks it throws a fire charge at something that burns within {@link #THROW} blocks, with open air
 * over it. Stone and tile roofs, and water, answer it; the charge can be shot down. Obeys mob griefing (the charge's own
 * rule). It throws while it marches, so it holds no movement.
 */
final class ArsonGoal extends Goal {
    static final int EVERY = 80;
    /** It throws once it is this near the target. */
    static final double NEAR = 24;
    static final int THROW = 12;
    /** Spots tried for something that burns, each throw. */
    static final int TRIES = 24;
    private final Mob mob;
    private int next;

    ArsonGoal(Mob mob) {
        this.mob = mob;
    }

    @Override
    public boolean canUse() {
        if (mob.tickCount < next) return false;
        next = mob.tickCount + EVERY;
        return mob.level() instanceof ServerLevel level && EventHooks.canEntityGrief(level, mob)
                && RaiderRoles.goal(mob).map(g -> g.closerToCenterThan(mob.position(), NEAR)).orElse(false);
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }

    @Override
    public void start() {
        if (mob.level() instanceof ServerLevel level) mark(level).ifPresent(p -> hurl(level, p));
    }

    /** Something in reach that burns, with air over it to catch. */
    private Optional<BlockPos> mark(ServerLevel level) {
        RandomSource r = mob.getRandom();
        BlockPos at = mob.blockPosition();
        for (int i = 0; i < TRIES; i++) {
            BlockPos p = at.offset(r.nextInt(2 * THROW + 1) - THROW, r.nextInt(9) - 2, r.nextInt(2 * THROW + 1) - THROW);
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && s.isFlammable(level, p, Direction.UP) && level.getBlockState(p.above()).isAir()) return Optional.of(p);
        }
        return Optional.empty();
    }

    private void hurl(ServerLevel level, BlockPos p) {
        Vec3 from = new Vec3(mob.getX(), mob.getEyeY() - 0.1, mob.getZ());
        Vec3 to = Vec3.atCenterOf(p).add(0, 0.5, 0).subtract(from);
        SmallFireball f = new SmallFireball(level, mob, to.normalize());
        f.setPos(from);
        mob.getLookControl().setLookAt(Vec3.atCenterOf(p));
        level.addFreshEntity(f);
        level.playSound(null, mob.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1F, 1F);
    }
}
