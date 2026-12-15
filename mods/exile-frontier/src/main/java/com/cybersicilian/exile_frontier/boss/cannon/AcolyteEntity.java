package com.cybersicilian.exile_frontier.boss.cannon;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;

/**
 * An acolyte of Maserrinth (#1961): lingers by day in the street or house of the Vigil it was stationed at, and at
 * dusk climbs to the Kneeling Ring and kneels facing the bore until night has fallen. It never looks at the living.
 */
public class AcolyteEntity extends VigilDeadEntity {
    /** How far from its place it lingers. */
    static final int LINGER = 20;
    /** Dusk: from a little before sunset until night has fallen (day time, 0 to 23999). */
    static final int DUSK_FROM = 11500;
    static final int DUSK_UNTIL = 14000;
    private static final String HOME = "Home";

    public AcolyteEntity(EntityType<? extends AcolyteEntity> type, Level level) {
        super(type, level);
    }

    /** Whether the acolytes kneel at this time of day. */
    public static boolean dusk(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= DUSK_FROM && t < DUSK_UNTIL;
    }

    /** Stations it: where it lingers. Its place at the Kneeling Ring follows from its slot. */
    void lingerAt(BlockPos home) {
        restrictTo(home, LINGER);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new KneelGoal(this));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (hasRestriction()) {
            tag.put(HOME, NbtUtils.writeBlockPos(getRestrictCenter()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, HOME).ifPresent(p -> restrictTo(p, LINGER));
    }

    @Override
    public String outfit() {
        return "cleric";
    }

    /** At dusk: to its place on the Kneeling Ring, then down on its knees, facing the bore. */
    private static final class KneelGoal extends Goal {
        /** How near its place counts as there, squared. */
        private static final double THERE = 2.25;
        /** Ticks between tries at the walk, and the tries after which one nobody is watching is simply there. */
        private static final int RETRY = 40;
        private static final int PATIENCE = 10;
        private final AcolyteEntity acolyte;
        private BlockPos place;
        private int tries;

        KneelGoal(AcolyteEntity acolyte) {
            this.acolyte = acolyte;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            if (acolyte.slot() < 0 || !dusk(acolyte.level().getDayTime()) || !VigilDead.inVigil(acolyte)) {
                return false;
            }
            place = VigilDead.kneelingPlace(acolyte.slot());
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return place != null && dusk(acolyte.level().getDayTime());
        }

        @Override
        public void start() {
            tries = 0;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            double x = place.getX() + 0.5, y = place.getY(), z = place.getZ() + 0.5;
            if (acolyte.distanceToSqr(x, y, z) > THERE) {
                acolyte.kneel(false);
                if (acolyte.tickCount % RETRY == 0 || acolyte.getNavigation().isDone()) {
                    if (++tries > PATIENCE && VigilDead.unseen(acolyte, place)) {
                        acolyte.moveTo(x, y, z, acolyte.getYRot(), 0.0F);
                    } else {
                        acolyte.getNavigation().moveTo(x, y, z, 1.0);
                    }
                }
                return;
            }
            acolyte.getNavigation().stop();
            float yaw = (float) (Mth.atan2(VigilDead.CENTRE_Z + 0.5 - acolyte.getZ(), VigilDead.CENTRE_X + 0.5 - acolyte.getX())
                    * Mth.RAD_TO_DEG) - 90.0F;
            acolyte.setYRot(yaw);
            acolyte.yBodyRot = yaw;
            acolyte.yHeadRot = yaw;
            acolyte.setXRot(25.0F);
            acolyte.kneel(true);
        }

        @Override
        public void stop() {
            acolyte.kneel(false);
            acolyte.getNavigation().stop();
            place = null;
        }
    }
}
