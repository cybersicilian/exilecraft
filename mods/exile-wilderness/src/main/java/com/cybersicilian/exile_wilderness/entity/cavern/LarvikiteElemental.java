package com.cybersicilian.exile_wilderness.entity.cavern;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;

/**
 * Larvikite Elemental: a hovering schiller-feldspar heart ringed by four orbiting larvikite plates.
 *
 * <p>Signature verb — <b>Shell Curl</b>: after taking 8+ damage (or dropping below half health while off cooldown), it
 * folds its orbiting stone plates flush around its core for {@link #SHELL_TICKS} ticks, deflecting projectiles and
 * shrugging off 80% of ordinary blows. A strike with a pickaxe pries and shatters the shell open immediately.
 */
public class LarvikiteElemental extends Monster {
    public static final int SHELL_TICKS = 65;
    public static final int SHELL_COOLDOWN = 110;
    private static final float CURL_THRESHOLD = 8.0F;

    private static final EntityDataAccessor<Boolean> SHELLED =
            SynchedEntityData.defineId(LarvikiteElemental.class, EntityDataSerializers.BOOLEAN);

    private int shellTimer;
    private int shellCooldown;
    private float damageSinceShell;

    public LarvikiteElemental(EntityType<? extends LarvikiteElemental> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.45)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHELLED, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public boolean shelled() {
        return entityData.get(SHELLED);
    }

    public void enterShell() {
        entityData.set(SHELLED, true);
        shellTimer = SHELL_TICKS;
        damageSinceShell = 0.0F;
        getNavigation().stop();
        playSound(SoundEvents.DEEPSLATE_PLACE, 1.0F, 0.75F);
    }

    public void breakShell(boolean crackedByPick) {
        entityData.set(SHELLED, false);
        shellTimer = 0;
        shellCooldown = SHELL_COOLDOWN;
        playSound(crackedByPick ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.DEEPSLATE_STEP, 1.0F,
                crackedByPick ? 0.9F : 1.1F);
        if (crackedByPick && level() instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                            com.cybersicilian.exile_wilderness.block.CavernStones.LARVIKITE.get().defaultBlockState()),
                    getX(), getY() + 0.7, getZ(), 18, 0.35, 0.35, 0.35, 0.08);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (shellCooldown > 0) shellCooldown--;
        if (shelled()) {
            getNavigation().stop();
            // Settle slowly toward the floor while curled in stone
            Vec3 dm = getDeltaMovement();
            setDeltaMovement(dm.x * 0.7, onGround() ? 0.0 : -0.14, dm.z * 0.7);
            if (--shellTimer <= 0) {
                breakShell(false);
            }
            return;
        }
        // Gentle hover: track target's chest height, or float ~1.2 blocks above cave floor
        LivingEntity target = getTarget();
        Vec3 dm = getDeltaMovement();
        double wy = dm.y * 0.8;
        if (target != null && target.isAlive()) {
            double wantY = target.getY() + 0.65;
            wy = Math.clamp((wantY - getY()) * 0.08, -0.15, 0.16);
            Vec3 horiz = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
            if (horiz.lengthSqr() > 2.25) {
                Vec3 dir = horiz.normalize().scale(0.045);
                setDeltaMovement(dm.x * 0.88 + dir.x, wy, dm.z * 0.88 + dir.z);
                return;
            }
        } else if (onGround()) {
            wy = 0.07;
        } else if (!level().getBlockState(blockPosition().below(2)).isAir()) {
            wy = Math.max(wy, 0.02);
        } else {
            wy = Math.min(wy, -0.04);
        }
        setDeltaMovement(dm.x * 0.88, wy, dm.z * 0.88);
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        return !shelled() && super.doHurtTarget(target);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (shelled() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (source.is(DamageTypeTags.IS_PROJECTILE)) {
                playSound(SoundEvents.ANVIL_LAND, 0.45F, 1.7F);
                return false;
            }
            if (isPickaxeStrike(source)) {
                breakShell(true);
                return super.hurt(source, amount * 1.35F);
            }
            playSound(SoundEvents.DEEPSLATE_HIT, 0.8F, 0.7F);
            return super.hurt(source, amount * 0.2F);
        }
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && shellCooldown <= 0) {
            damageSinceShell += amount;
            if (damageSinceShell >= CURL_THRESHOLD || getHealth() <= getMaxHealth() * 0.5F) {
                enterShell();
            }
        }
        return hit;
    }

    public static boolean isPickaxeStrike(DamageSource source) {
        if (source.getDirectEntity() instanceof LivingEntity attacker) {
            ItemStack held = attacker.getMainHandItem();
            return held.is(ItemTags.PICKAXES) || held.canPerformAction(ItemAbilities.PICKAXE_DIG);
        }
        return false;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.AMETHYST_BLOCK_CHIME;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.DEEPSLATE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.DEEPSLATE_BREAK;
    }

    public static boolean checkSpawnRules(EntityType<LarvikiteElemental> type, ServerLevelAccessor level,
                                          MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && pos.getY() < 48
                && Monster.isDarkEnoughToSpawn(level, pos, random)
                && checkMobSpawnRules(type, level, reason, pos, random);
    }
}
