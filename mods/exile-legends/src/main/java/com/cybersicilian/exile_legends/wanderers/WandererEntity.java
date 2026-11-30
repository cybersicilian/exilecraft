package com.cybersicilian.exile_legends.wanderers;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code exile_legends:wanderer}: one entity type for every wanderer; its look and abilities come from the generated
 * spec it is bound to (WandererData). It keeps to its depth band around its lair and leaves the world when no player
 * is near; it is never saved roaming. Placeholder look: the spider model, scaled by the body plan through the scale
 * attribute, textured by material (art need: one model per body plan, one texture per material).
 */
public class WandererEntity extends Monster {
    private static final EntityDataAccessor<Integer> SPEC = SynchedEntityData.defineId(WandererEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> TEXTURE = SynchedEntityData.defineId(WandererEntity.class, EntityDataSerializers.STRING);
    /** How far from its lair a wanderer roams. */
    static final int ROAM = 40;
    /** A wanderer leaves the world when no player is this close. */
    static final int LEAVE_RANGE = 128;

    private WandererGen.Spec spec;
    private boolean climbs;
    private int breathCooldown = 60;

    public WandererEntity(EntityType<? extends WandererEntity> type, Level level) {
        super(type, level);
        this.xpReward = 60;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SPEC, -1);
        builder.define(TEXTURE, "spider");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 1.0));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                p -> spec == null || spec.band().contains(p.getY())));
    }

    /** Binds this body to a wanderer: name, size, toughness, speed, lair. */
    void bind(WandererGen.Spec s) {
        this.spec = s;
        entityData.set(SPEC, s.id());
        entityData.set(TEXTURE, s.material().texture());
        climbs = s.body().climbs();
        setCustomName(Component.literal(s.title()));
        setCustomNameVisible(false);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(s.body().health());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(s.body().speed());
        getAttribute(Attributes.ARMOR).setBaseValue(s.material().armor());
        getAttribute(Attributes.SCALE).setBaseValue(s.body().scale());
        setHealth(getMaxHealth());
        restrictTo(new BlockPos(s.lairX(), s.lairY(), s.lairZ()), ROAM);
    }

    public int specId() { return entityData.get(SPEC); }

    public String texture() { return entityData.get(TEXTURE); }

    WandererGen.Spec spec() { return spec; }

    @Override
    public boolean fireImmune() {
        return (spec != null && spec.material().fireproof()) || super.fireImmune();
    }

    @Override
    public boolean onClimbable() {
        return climbs && horizontalCollision;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;   // it leaves on its own terms, below
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && spec != null && !spec.ability().breath() && target instanceof LivingEntity living) {
            WandererAbilities.apply(spec.ability(), (ServerLevel) level(), this, living);
        }
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (spec == null) {
            discard();   // a body with no wanderer (spec lost): nothing to be
            return;
        }
        if (tickCount % 20 == 0) {
            if (level().getNearestPlayer(this, LEAVE_RANGE) == null) {
                discard();
                return;
            }
            if (!spec.band().contains(getY() - 2) && !spec.band().contains(getY() + 2)) {
                // Out of its depth: back to the lair, as it would crawl back given time.
                teleportTo(spec.lairX() + 0.5, spec.lairY(), spec.lairZ() + 0.5);
            }
        }
        LivingEntity target = getTarget();
        if (spec.ability().breath() && target != null && --breathCooldown <= 0 && distanceToSqr(target) < 6 * 6 && hasLineOfSight(target)) {
            breathCooldown = 80 + random.nextInt(40);
            WandererAbilities.breathe(spec.ability(), (ServerLevel) level(), this, target);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("spec", specId());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SPEC, tag.getInt("spec"));
        // The spec itself is re-bound by WanderersEvents when the entity joins the level.
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SPIDER_STEP, 0.6F, 0.6F);
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
