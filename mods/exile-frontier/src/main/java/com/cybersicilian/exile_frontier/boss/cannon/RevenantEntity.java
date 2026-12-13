package com.cybersicilian.exile_frontier.boss.cannon;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.level.Level;

/**
 * A revenant of the Vigil (#1961): one of the dead who keep the Cannon's four chargers. It stands by its charger and
 * tends it, ignores the living as the acolytes do, and when it is struck down it rises again where it fell
 * ({@link VigilDead#fell}).
 */
public class RevenantEntity extends VigilDeadEntity {
    /** How far from its post it keeps. */
    static final int KEEP = 3;
    /** Ticks between the motions that show it tending the charger. */
    private static final int TEND_EVERY = 60;
    private static final String CHARGER = "Charger";
    /** The charger it keeps, which it turns to. */
    private BlockPos charger;

    public RevenantEntity(EntityType<? extends RevenantEntity> type, Level level) {
        super(type, level);
    }

    /** Stations it: the post it stands at and the charger it keeps. */
    void keep(BlockPos post, BlockPos charger) {
        restrictTo(post, KEEP);
        this.charger = charger;
    }

    BlockPos charger() {
        return charger;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (charger != null && isAlive() && tickCount % TEND_EVERY == 0) {
            getLookControl().setLookAt(charger.getX() + 0.5, charger.getY() + 0.5, charger.getZ() + 0.5);
            swing(InteractionHand.MAIN_HAND);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (charger != null) {
            tag.put(CHARGER, NbtUtils.writeBlockPos(charger));
        }
        if (hasRestriction()) {
            tag.put("Post", NbtUtils.writeBlockPos(getRestrictCenter()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, CHARGER).ifPresent(p -> charger = p);
        NbtUtils.readBlockPos(tag, "Post").ifPresent(p -> restrictTo(p, KEEP));
    }

    @Override
    public String outfit() {
        return "guard";
    }
}
