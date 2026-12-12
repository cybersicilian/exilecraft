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
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Gorgon: the serpent-crowned marble guardian of the Marble Galleries (inspired by Terraria's Medusa).
 *
 * <p>Signature verb — <b>Petrifying Gaze</b>: stops and rears up for a 28-tick diegetic windup (serpentine hiss and
 * emerald-gold glints at her brow), then releases her glare. Any foe within {@link #GAZE_RANGE} blocks with clear
 * line of sight who is <i>looking toward her eyes</i> is locked in stone for {@link #PETRIFY_TICKS} ticks — frozen
 * stiff and vulnerable to shatter damage from falls and blows. Averting your gaze or stepping behind a marble column
 * breaks the glare cleanly.
 */
public class Gorgon extends Monster {
    public static final double GAZE_RANGE = 14.0;
    public static final int GAZE_WINDUP = 28;
    public static final int GAZE_TOTAL = 38;
    public static final int GAZE_COOLDOWN = 115;
    public static final int PETRIFY_TICKS = 50;
    public static final String PETRIFIED_UNTIL_TAG = "exile_gorgon_petrified_until";

    private static final EntityDataAccessor<Integer> GAZE_TICKS =
            SynchedEntityData.defineId(Gorgon.class, EntityDataSerializers.INT);

    private int gazeCooldown = 40;

    public Gorgon(EntityType<? extends Gorgon> type, Level level) {
        super(type, level);
        this.xpReward = 14;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 38.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ARMOR, 5.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.35)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GAZE_TICKS, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.05, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Current tick of the gaze windup/channel (`0` when not gazing). */
    public int gazeTicks() {
        return entityData.get(GAZE_TICKS);
    }

    public boolean gazing() {
        return gazeTicks() > 0;
    }

    public void beginGaze() {
        entityData.set(GAZE_TICKS, 1);
        getNavigation().stop();
        playSound(SoundEvents.SILVERFISH_AMBIENT, 1.2F, 0.55F);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (gazeCooldown > 0) gazeCooldown--;

        int gt = gazeTicks();
        LivingEntity target = getTarget();
        if (gt > 0) {
            getNavigation().stop();
            if (target != null) {
                getLookControl().setLookAt(target, 35.0F, 35.0F);
            }
            if (gt < GAZE_WINDUP && gt % 4 == 0 && level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getEyeY(), getZ(),
                        3, 0.22, 0.12, 0.22, 0.02);
            }
            if (gt == GAZE_WINDUP) {
                fireGaze();
            }
            if (gt >= GAZE_TOTAL) {
                entityData.set(GAZE_TICKS, 0);
                gazeCooldown = GAZE_COOLDOWN;
            } else {
                entityData.set(GAZE_TICKS, gt + 1);
            }
            return;
        }

        if (target != null && target.isAlive() && gazeCooldown <= 0
                && distanceToSqr(target) <= GAZE_RANGE * GAZE_RANGE && hasLineOfSight(target)) {
            beginGaze();
        }
    }

    /** Checks every nearby viewer and petrifies those looking toward the Gorgon's eyes with unobstructed sight. */
    public int fireGaze() {
        playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.85F, 1.55F);
        int struck = 0;
        for (LivingEntity viewer : level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(GAZE_RANGE), this::canPetrify)) {
            if (isViewerMeetingGaze(viewer, this)) {
                petrify(viewer, PETRIFY_TICKS);
                struck++;
            }
        }
        return struck;
    }

    private boolean canPetrify(LivingEntity candidate) {
        if (candidate == this || !candidate.isAlive() || candidate instanceof Gorgon || candidate instanceof Hoplite) {
            return false;
        }
        if (candidate instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return false;
        }
        return distanceToSqr(candidate) <= GAZE_RANGE * GAZE_RANGE && hasLineOfSight(candidate);
    }

    /** True when {@code viewer}'s look vector points within ~55 degrees of {@code gorgon}'s eyes. */
    public static boolean isViewerMeetingGaze(LivingEntity viewer, LivingEntity gorgon) {
        Vec3 look = viewer.getViewVector(1.0F).normalize();
        Vec3 toEyes = new Vec3(
                gorgon.getX() - viewer.getX(),
                gorgon.getEyeY() - viewer.getEyeY(),
                gorgon.getZ() - viewer.getZ());
        if (toEyes.lengthSqr() < 1.0E-4) return false;
        return look.dot(toEyes.normalize()) >= 0.57;
    }

    /** Freezes {@code victim} stone-stiff for {@code ticks}, marking them for petrified shatter bonus damage. */
    public static void petrify(LivingEntity victim, int ticks) {
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, true, true));
        victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks, 3, false, false, true));
        Vec3 dm = victim.getDeltaMovement();
        victim.setDeltaMovement(0.0, Math.min(dm.y, -0.15), 0.0);
        victim.hurtMarked = true;
        victim.getPersistentData().putLong(PETRIFIED_UNTIL_TAG, victim.level().getGameTime() + ticks);
        victim.playSound(SoundEvents.CALCITE_PLACE, 1.1F, 0.7F);
        if (victim.level() instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                            com.cybersicilian.exile_wilderness.block.CavernStones.MARBLE.get().defaultBlockState()),
                    victim.getX(), victim.getY() + victim.getBbHeight() * 0.5, victim.getZ(),
                    22, 0.28, 0.45, 0.28, 0.05);
        }
    }

    public static boolean isPetrified(LivingEntity entity) {
        long until = entity.getPersistentData().getLong(PETRIFIED_UNTIL_TAG);
        return until > entity.level().getGameTime();
    }

    /** Petrified creatures shatter harder under falls and physical blows (Terraria Medusa lesson). */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!isPetrified(victim)) return;
        DamageSource src = event.getSource();
        if (src.is(DamageTypeTags.IS_FALL) || src.getEntity() != null) {
            event.setAmount(event.getAmount() * 1.65F);
            victim.playSound(SoundEvents.CALCITE_BREAK, 1.0F, 0.8F);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CALCITE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.CALCITE_BREAK;
    }

    public static boolean checkSpawnRules(EntityType<Gorgon> type, ServerLevelAccessor level,
                                          MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && pos.getY() < 48
                && Monster.isDarkEnoughToSpawn(level, pos, random)
                && checkMonsterSpawnRules(type, level, reason, pos, random);
    }
}
