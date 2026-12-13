package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A thornback (#2487, docs/progression/balance/roster.json): a large hedge-dwelling insectivore armed along the back
 * with barbed quills, short-tempered rather than predatory. The first lesson that hitting is not always right.
 * <ul>
 *   <li><b>Thornback</b> ({@code Spinodorsum commune}, common, Acts 0-1): struck, it curls into a ball with a snap,
 *   and every blow on the ball pricks the striker ({@link ThornCurl}). Wait for it to uncurl.</li>
 *   <li><b>Quillcaster</b> ({@code S. jaculator}, skirmisher, Acts 2-3): never closes. It turns its back, shakes with
 *   a dry rattle and throws a fan of quills with gaps in it ({@link QuillVolley}).</li>
 * </ul>
 * Break its quills ({@link WildParts#QUILLS}: its back, safe to strike while it is uncurled) and the ball pricks
 * nobody and the Quillcaster has nothing to throw.
 */
public class ThornbackEntity extends WildBeast {
    static final int RATTLE_EVERY = 60;
    static final double RATTLE_NEAR = 5.0;

    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;

    public ThornbackEntity(EntityType<? extends ThornbackEntity> type, Level level) {
        super(type, level, "thornback", type == WildFauna.QUILLCASTER.get() ? "turn" : "rattle",
                type == WildFauna.QUILLCASTER.get() ? "volley" : "curl");
    }

    /** The Thornback: a common mob of Acts 0 and 1; its bite is mild, its ball is not. */
    public static AttributeSupplier.Builder thornback() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 2.5)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    /** The Quillcaster: a skirmisher of Acts 2 and 3. */
    public static AttributeSupplier.Builder quillcaster() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 4.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** The Quillcaster's form: it throws instead of curling. */
    public boolean casts() {
        return getType() == WildFauna.QUILLCASTER.get();
    }

    Goal verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return casts() ? WildParts.QUILLCASTER : WildParts.THORNBACK;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        if (getType() == WildFauna.QUILLCASTER.get()) {
            verb = new QuillVolley(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.0, 1.3));
        } else {
            verb = new ThornCurl(this);
            goalSelector.addGoal(2, verb);
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        }
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** The Thornback's warning: it rattles its quills at whoever comes near, before anyone has struck it. */
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !(verb instanceof ThornCurl curl) || curl.curled()) return;
        LivingEntity target = getTarget();
        if (target != null && tickCount % RATTLE_EVERY == 0 && distanceTo(target) <= RATTLE_NEAR) {
            tell();
            playSound(SoundEvents.BAMBOO_WOOD_HIT, 1.0F, 1.8F);
        }
    }

    /** A blow on the curled ball is mostly turned and pricks its striker; a blow on the uncurled animal curls it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && verb instanceof ThornCurl curl && curl.curled()) {
            curl.prick(source);
            amount *= ThornCurl.BALL_TAKES;
        }
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && verb instanceof ThornCurl curl) curl.struck();
        return hit;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.FOX_SNIFF;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.FOX_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.FOX_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.PIG_STEP, 0.15F, 1.2F);
    }

    @Override
    public float getVoicePitch() {
        return 0.6F + (random.nextFloat() - 0.5F) * 0.2F;
    }
}
