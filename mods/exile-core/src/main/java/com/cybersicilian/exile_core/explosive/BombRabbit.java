package com.cybersicilian.exile_core.explosive;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A rabbit with a lit powder bomb strapped to its back (a powder bomb used on a grown rabbit, {@link Explosives}): it
 * hops at the nearest hostile and goes off beside it, or where it is when the fuse runs out or it dies. The blast is
 * the powder bomb's, credited to whoever strapped it on.
 */
public final class BombRabbit extends Rabbit {
    private static final int FUSE = 300;
    /** Blows within this many blocks of its target. */
    private static final double REACH = 1.5;
    private int fuse = FUSE;
    @Nullable private UUID strapper;
    private boolean spent;

    public BombRabbit(EntityType<? extends BombRabbit> type, Level level) {
        super(type, level);
    }

    void strappedBy(UUID player) {
        strapper = player;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Charge());
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.6));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Mob.class, 5, false, false, m -> m instanceof Enemy));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (tickCount % 2 == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY() + getBbHeight() + 0.2, getZ(), 0, 0.02, 0);
            return;
        }
        if (--fuse <= 0) blow();
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        blow();
    }

    /** Its bomb taken off unlit (Bomb Squad's snuff): gone without a blast; {@link Defusing} puts a rabbit back. */
    void defuse() {
        spent = true;
        discard();
    }

    private void blow() {
        if (spent || !(level() instanceof ServerLevel level)) return;
        spent = true;
        Entity owner = strapper == null ? null : level.getEntity(strapper);
        Blasts.burst(level, this, owner, ChargeKind.POWDER_BOMB, position().add(0, getBbHeight() / 2, 0), Direction.DOWN);
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fuse", fuse);
        if (strapper != null) tag.putUUID("Strapper", strapper);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        fuse = tag.contains("Fuse") ? tag.getInt("Fuse") : FUSE;
        strapper = tag.hasUUID("Strapper") ? tag.getUUID("Strapper") : null;
    }

    /** Hop at the target and go off beside it. */
    private final class Charge extends Goal {
        Charge() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive();
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getNavigation().moveTo(t, 2.2);
            if (distanceToSqr(t) < REACH * REACH) blow();
        }
    }
}
