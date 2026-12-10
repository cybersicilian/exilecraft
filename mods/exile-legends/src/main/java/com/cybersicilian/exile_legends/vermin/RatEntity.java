package com.cybersicilian.exile_legends.vermin;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.body.ExileBody;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code exile_legends:rat}: a small pest that comes to open food. It runs from cats, goes straight for the store
 * it was drawn to, spoils what it reaches, and bites only when cornered, sometimes passing on food poisoning.
 * Its look is Exile Core's rat remodel in black (the silverfish only where that is missing).
 */
public class RatEntity extends Monster {
    private BlockPos store;
    private int raidCooldown;
    private int raids;

    public RatEntity(EntityType<? extends RatEntity> type, Level level) {
        super(type, level);
        this.xpReward = 1;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Cat.class, 8.0F, 1.2, 1.5));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(3, new RaidStoreGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** The store or heap this rat was drawn to. */
    public void setStore(BlockPos pos) {
        this.store = pos == null ? null : pos.immutable();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof ServerPlayer player && random.nextDouble() < VerminRules.BITE_SICKNESS) {
            ExileBody.sicken(player, Sickness.FOOD_POISONING);
        }
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (raidCooldown > 0) raidCooldown--;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (store != null) tag.put("store", NbtUtils.writeBlockPos(store));
        tag.putInt("raids", raids);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        store = NbtUtils.readBlockPos(tag, "store").orElse(null);
        raids = tag.getInt("raids");
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SILVERFISH_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SILVERFISH_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SILVERFISH_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SILVERFISH_STEP, 0.15F, 1.2F);
    }

    /** Walks to the store and spoils some of it, then waits a minute before going back; gives up after three raids. */
    private final class RaidStoreGoal extends Goal {
        private int ticks;

        RaidStoreGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return store != null && raidCooldown <= 0 && getTarget() == null;
        }

        @Override
        public boolean canContinueToUse() {
            return store != null && ticks < 600 && getTarget() == null;
        }

        @Override
        public void start() {
            ticks = 0;
            getNavigation().moveTo(store.getX() + 0.5, store.getY(), store.getZ() + 0.5, 1.0);
        }

        @Override
        public void tick() {
            ticks++;
            if (distanceToSqr(store.getX() + 0.5, store.getY() + 0.5, store.getZ() + 0.5) < 2.5 * 2.5) {
                if (level() instanceof ServerLevel server) VerminFood.spoil(server, store);
                raidCooldown = 1200;
                if (++raids >= 3) store = null;
                ticks = 600;
            } else if (ticks % 40 == 0 && getNavigation().isDone()) {
                getNavigation().moveTo(store.getX() + 0.5, store.getY(), store.getZ() + 0.5, 1.0);
            }
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }
    }
}
