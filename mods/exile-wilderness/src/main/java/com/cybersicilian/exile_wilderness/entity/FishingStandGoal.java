package com.cybersicilian.exile_wilderness.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.level.LevelReader;

/** A heron or a kingfisher goes to the edge of good water ({@link FishingGround}) and stands there, looking down at it. */
class FishingStandGoal extends MoveToBlockGoal {
    private static final int STAND_TICKS = 600;
    private int stood;

    FishingStandGoal(WildBird bird) {
        super(bird, 1.0, 12, 3);
    }

    @Override
    public void start() {
        super.start();
        stood = 0;
    }

    @Override
    public boolean canContinueToUse() {
        return stood < STAND_TICKS && super.canContinueToUse();
    }

    @Override
    public void tick() {
        super.tick();
        if (!isReachedTarget()) return;
        stood++;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos w = blockPos.relative(d);
            if (WildBird.waterAt(mob.level(), w)) {
                mob.getLookControl().setLookAt(w.getX() + 0.5, w.getY() + 0.5, w.getZ() + 0.5);
                return;
            }
        }
    }

    @Override
    protected boolean isValidTarget(LevelReader level, BlockPos pos) {
        if (!level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP) || !level.getBlockState(pos.above()).isAir()) return false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (FishingGround.good(level, pos.relative(d))) return true;
        }
        return false;
    }
}
