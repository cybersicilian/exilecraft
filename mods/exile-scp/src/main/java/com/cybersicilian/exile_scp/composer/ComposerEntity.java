package com.cybersicilian.exile_scp.composer;

import com.cybersicilian.exile_scp.quiet.Quiet;
import com.cybersicilian.exile_scp.specimen.Specimen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import java.util.EnumSet;

/**
 * EX-002 Composer: a towering thing in a cracked porcelain shell, humming through the holes in its chest. It is
 * deaf and hunts only what it sees. It can't fit through a door, but its arms reach through one. Nothing but a
 * blast hurts it; anything else only staggers it. Close in front of it, it winds up and grabs, and the grab kills;
 * a little further it smacks; right behind it, it stomps. Out of its sight long enough, you are forgotten.
 * Numbers in {@link ComposerRules}.
 */
public class ComposerEntity extends Specimen {
    /** 0 idle, 1 winding up a grab (arms raised), for the model. */
    private static final EntityDataAccessor<Boolean> REACHING =
            SynchedEntityData.defineId(ComposerEntity.class, EntityDataSerializers.BOOLEAN);

    private int unseen;
    private int stagger;
    private int cooldown;
    private int windup = -1;

    public ComposerEntity(EntityType<? extends ComposerEntity> type, Level level) {
        super(type, level);
        this.xpReward = 40;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, ComposerRules.HEALTH)
                .add(Attributes.MOVEMENT_SPEED, ComposerRules.SPEED)
                .add(Attributes.FOLLOW_RANGE, ComposerRules.SIGHT)
                .add(Attributes.ATTACK_DAMAGE, ComposerRules.SMACK_DAMAGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(REACHING, false);
    }

    public boolean isReaching() { return entityData.get(REACHING); }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new HuntGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        // Sight only: it must see a player to take it as prey.
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, null));
    }

    @Override
    public void setTarget(LivingEntity target) {
        if (target != null && getTarget() == null && !level().isClientSide()) {
            level().playSound(null, blockPosition(), SoundEvents.GHAST_WARN, SoundSource.HOSTILE, 2.0F, 0.5F);
        }
        unseen = 0;
        super.setTarget(target);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (cooldown > 0) cooldown--;
        if (stagger > 0) {
            stagger--;
            getNavigation().stop();
            cancelGrab();
            return;
        }
        LivingEntity target = getTarget();
        if (target == null) {
            cancelGrab();
            return;
        }
        boolean seen = getSensing().hasLineOfSight(target);
        unseen = seen ? 0 : unseen + 1;
        if (unseen > ComposerRules.GIVE_UP_TICKS) {
            setTarget(null);
            return;
        }
        if (windup >= 0) {
            getNavigation().stop();
            getLookControl().setLookAt(target, 30, 30);
            if (++windup >= ComposerRules.GRAB_WINDUP) {
                if (seen && ComposerRules.choose(distanceTo(target), facing(target)) == ComposerRules.Attack.GRAB) {
                    if (target.hurt(damageSources().mobAttack(this), ComposerRules.GRAB_DAMAGE)) landHit(target);
                    playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.5F, 0.5F);
                }
                cancelGrab();
                cooldown = ComposerRules.ATTACK_COOLDOWN;
            }
            return;
        }
        if (!seen || cooldown > 0) return;
        switch (ComposerRules.choose(distanceTo(target), facing(target))) {
            case GRAB -> {
                windup = 0;
                entityData.set(REACHING, true);
                playSound(SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 2.0F, 1.4F);
            }
            case SMACK -> {
                swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                doHurtTarget(target);
                cooldown = ComposerRules.ATTACK_COOLDOWN;
            }
            case STOMP -> {
                for (LivingEntity near : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(ComposerRules.STOMP_RANGE),
                        e -> e != this && !(e instanceof ComposerEntity))) {
                    if (near.hurt(damageSources().mobAttack(this), ComposerRules.STOMP_DAMAGE)) landHit(near);
                }
                playSound(SoundEvents.RAVAGER_STEP, 2.0F, 0.6F);
                cooldown = ComposerRules.ATTACK_COOLDOWN;
            }
            case NONE -> { }
        }
    }

    private void cancelGrab() {
        windup = -1;
        if (isReaching()) entityData.set(REACHING, false);
    }

    /** The dot of where it faces with the way to the target: 1 straight ahead, -1 straight behind. */
    private double facing(LivingEntity target) {
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        Vec3 to = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        return to.lengthSqr() < 1.0E-4 ? 1 : look.dot(to.normalize());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide()) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return super.hurt(source, amount * ComposerRules.BLAST_MULTIPLIER);
        // Anything else: a stagger, a clink of porcelain, and it turns on whoever it can see did it.
        stagger = ComposerRules.STAGGER_TICKS;
        playSound(SoundEvents.DECORATED_POT_HIT, 1.5F, 0.6F);
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this && getSensing().hasLineOfSight(attacker)
                && !(attacker instanceof Player p && (p.isCreative() || p.isSpectator()))) {
            setTarget(attacker);
        }
        return false;
    }

    /** Whether the last hit only staggered it (for tests and the bestiary's behaviour line). */
    public boolean isStaggered() { return stagger > 0; }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(); }

    @Override
    public float getVoicePitch() { return 0.5F + random.nextFloat() * 0.05F; }

    @Override
    public int getAmbientSoundInterval() { return 60; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.DECORATED_POT_HIT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.DECORATED_POT_SHATTER; }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(SoundEvents.RAVAGER_STEP, 0.5F, 0.7F);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("stagger", stagger);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stagger = tag.getInt("stagger");
    }

    /** Natural spawns: only in the Quiet, out in the open, never near another Composer. */
    public static boolean checkSpawn(EntityType<ComposerEntity> type, ServerLevelAccessor level, MobSpawnType reason,
                                     BlockPos pos, RandomSource random) {
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) return true;
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getLevel().dimension().equals(Quiet.LEVEL)) return false;
        if (!level.canSeeSky(pos)) return false;
        double r = ComposerRules.SPAWN_SPACING;
        return level.getEntitiesOfClass(ComposerEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(r, 32, r)).isEmpty();
    }

    /** Follows what it sees at a hunting pace; stops to let the attack logic act when close. */
    private final class HuntGoal extends Goal {
        HuntGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override
        public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (stagger > 0 || windup >= 0) return;
            if (distanceTo(target) > ComposerRules.GRAB_RANGE * 0.8 && tickCount % 5 == 0) {
                getNavigation().moveTo(target, ComposerRules.CHASE);
            }
        }

        @Override
        public void stop() { getNavigation().stop(); }
    }
}
