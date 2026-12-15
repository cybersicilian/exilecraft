package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Flitterfang (docs/plans/mob-rosters.md, wave 2; {@code Dentivolans gregalis}, swarm, Acts 1-3): a cave bat
 * with a mouth too big for it. Its verb is <b>flush</b>: a colony hangs asleep from the roof (its pose), and light
 * or noise drops all of it at once. Each bat looks every {@link #LOOK} ticks: block light of {@link #LIGHT} or more
 * where it hangs, or a player within {@link #NEAR} blocks who is not sneaking, wakes it and every Flitterfang within
 * {@link #COLONY} blocks. Sneak under in the dark and they sleep on. Awake, they swoop ({@link RingBeast.Swoop}).
 */
public class FlitterfangEntity extends RingBeast {
    static final int LOOK = 10, LIGHT = 8, ROOF = 12;
    static final double NEAR = 6.0, COLONY = 10.0;
    private boolean roosted;

    public FlitterfangEntity(EntityType<? extends FlitterfangEntity> type, Level level) {
        super(type, level, "flitterfang", "drop", "bite");
        takeWing();
    }

    public static AttributeSupplier.Builder flitterfang() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 1.5)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return RingParts.FLITTERFANG;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return wingNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new Swoop(this));
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** Goes up to the roof over it and hangs there. False where there is no roof in reach. */
    boolean roost() {
        BlockPos.MutableBlockPos at = blockPosition().mutable();
        for (int up = 0; up <= ROOF; up++) {
            at.move(0, 1, 0);
            if (level().getBlockState(at).isAir()) continue;
            if (!level().getBlockState(at).isFaceSturdy(level(), at, net.minecraft.core.Direction.DOWN)) return false;
            setPos(at.getX() + 0.5, at.getY() - getBbHeight(), at.getZ() + 0.5);
            setDeltaMovement(Vec3.ZERO);
            setPosed(true);
            return true;
        }
        return false;
    }

    /** Wakes it and its colony onto {@code who} (null: they wake with no one to go for). */
    void flush(@Nullable Player who) {
        for (FlitterfangEntity bat : level().getEntitiesOfClass(FlitterfangEntity.class, getBoundingBox().inflate(COLONY))) {
            if (!bat.posed()) continue;
            bat.setPosed(false);
            bat.tell();
            if (who != null) bat.setTarget(who);
        }
        playSound(SoundEvents.BAT_TAKEOFF, 1.5F, 0.8F);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) return;
        if (!roosted) {
            roosted = true;
            if (getTarget() == null) roost();
        }
        if (!posed()) return;
        setDeltaMovement(Vec3.ZERO);
        if (tickCount % LOOK != 0) return;
        Player near = level().getNearestPlayer(this, NEAR);
        boolean heard = near != null && !near.isCreative() && !near.isSpectator() && !near.isCrouching();
        if (heard || level().getBrightness(LightLayer.BLOCK, blockPosition()) >= LIGHT) {
            flush(heard ? near : level().getNearestPlayer(this, COLONY * 2.0));
        }
    }

    /** A blow wakes the colony. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && posed() && !level().isClientSide) flush(source.getEntity() instanceof Player player ? player : null);
        return hit;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return posed() ? null : SoundEvents.BAT_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BAT_DEATH;
    }
}
