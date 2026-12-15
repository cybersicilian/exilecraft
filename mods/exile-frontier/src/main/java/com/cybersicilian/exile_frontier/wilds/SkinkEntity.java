package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;

/**
 * A wall skink (#2487, docs/progression/balance/roster.json): a broad-toed rock lizard that holds sheer stone as
 * easily as flat ground, so high ground is no safety from any of the three.
 * <ul>
 *   <li><b>Wall Skink</b> ({@code Scansordracus viridis}, common, Acts 1-2): climbs, and drops onto whoever stands
 *   below it ({@link SkinkDrop}).</li>
 *   <li><b>Canyon Leaper</b> ({@code S. saltator}, skirmisher, Acts 3-4): braces against the rock and springs across
 *   gaps onto a perched target ({@link SkinkLeap}).</li>
 *   <li><b>Gloom Skink</b> ({@code S. tenax}, bruiser, Acts 5-6): anchors, swells its violet throat and yanks its
 *   target out of cover with its tongue ({@link SkinkSnare}); a blow while it swells makes it swallow the tongue.</li>
 * </ul>
 * Break its legs ({@link WildParts#LEGS}) and it can neither climb nor leap. Its fall costs it nothing.
 */
public class SkinkEntity extends WildBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;
    private boolean climbing;
    private int letGo;

    public SkinkEntity(EntityType<? extends SkinkEntity> type, Level level) {
        super(type, level, "wall_skink",
                type == WildFauna.CANYON_LEAPER.get() ? "brace" : type == WildFauna.GLOOM_SKINK.get() ? "anchor" : "hiss",
                type == WildFauna.CANYON_LEAPER.get() ? "spring" : type == WildFauna.GLOOM_SKINK.get() ? "snare" : "drop");
    }

    /** The Wall Skink: a common mob of Acts 1 and 2. */
    public static AttributeSupplier.Builder wallSkink() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 32.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 4.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** The Canyon Leaper: a skirmisher of Acts 3 and 4, frailer than its leap suggests. */
    public static AttributeSupplier.Builder canyonLeaper() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 36.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 5.5)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** The Gloom Skink: a bruiser of Acts 5 and 6; slow, and its tongue is the danger. */
    public static AttributeSupplier.Builder gloomSkink() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 180.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    Goal verb() {
        return verb;
    }

    /** Lets go of the wall for {@code ticks}: it falls. */
    void letGo(int ticks) {
        letGo = ticks;
        climbing = false;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return getType() == WildFauna.CANYON_LEAPER.get() ? WildParts.CANYON_LEAPER
                : getType() == WildFauna.GLOOM_SKINK.get() ? WildParts.GLOOM_SKINK : WildParts.WALL_SKINK;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        verb = getType() == WildFauna.CANYON_LEAPER.get() ? new SkinkLeap(this)
                : getType() == WildFauna.GLOOM_SKINK.get() ? new SkinkSnare(this) : new SkinkDrop(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (letGo > 0) letGo--;
        climbing = letGo == 0 && horizontalCollision && !broken(WildParts.LEGS);
    }

    /** Sheer stone is a floor to it, while its legs are whole and it has not let go. */
    @Override
    public boolean onClimbable() {
        return climbing;
    }

    /** A blow while the Gloom Skink swells its throat makes it swallow its tongue. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && verb instanceof SkinkSnare snare) snare.flinch();
        return hit;
    }

    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        boolean hit = super.hurtPart(part, source, amount);
        if (hit && verb instanceof SkinkSnare snare) snare.flinch();
        return hit;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.FROG_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.FROG_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.FROG_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.FROG_STEP, 0.15F, 1.2F);
    }

    @Override
    public float getVoicePitch() {
        return getType() == WildFauna.GLOOM_SKINK.get() ? 0.5F : 0.8F + (random.nextFloat() - 0.5F) * 0.2F;
    }
}
