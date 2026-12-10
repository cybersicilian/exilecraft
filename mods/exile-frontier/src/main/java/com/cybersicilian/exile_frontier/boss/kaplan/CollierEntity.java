package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_commons.look.Wearer;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * One of Kaplan's colliers (docs/bosses/23-kaplan.md, "Who it is" and "Adds"): soot-black workers who followed him down
 * after the heat. Drawn by the shared look kit ({@link Wearer}, Exile Commons' {@code FolkRenderer}), in the collier's
 * outfit. Out of a fight they are the keep's garrison ({@link KeepGarrison}): each works the Bailey clamp it was set
 * at, tending it with a swing now and then, and turns on any player who has come in through the gate. The fight's two
 * jobs (peggers and stokers, #1942) are to be built on this same entity.
 */
public class CollierEntity extends PathfinderMob implements Wearer {
    /** How far from its clamp it works. */
    static final int WORK_RANGE = 8;
    /** Ticks between the swings that show it tending the clamp. */
    private static final int TEND_EVERY = 40;
    private static final String HOME = "Clamp";

    public CollierEntity(EntityType<? extends CollierEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12.0).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.ATTACK_DAMAGE, 3.0);
    }

    /** Sets the clamp it works. */
    void workAt(BlockPos clamp) {
        restrictTo(clamp, WORK_RANGE);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                e -> e instanceof Player p && KeepGarrison.insideWalls(this, p)));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getTarget() == null && hasRestriction() && tickCount % TEND_EVERY == 0
                && getRestrictCenter().distSqr(blockPosition()) <= (WORK_RANGE / 2) * (WORK_RANGE / 2)) {
            BlockPos clamp = getRestrictCenter();
            getLookControl().setLookAt(clamp.getX() + 0.5, clamp.getY() + 1.0, clamp.getZ() + 0.5);
            swing(InteractionHand.MAIN_HAND); // raking the clamp's turf
        }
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
        NbtUtils.readBlockPos(tag, HOME).ifPresent(p -> restrictTo(p, WORK_RANGE));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public UUID lookSeed() {
        return getUUID();
    }

    @Override
    public String outfit() {
        return "collier";
    }
}
