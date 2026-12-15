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
 * The Knocker (docs/plans/mob-rosters.md; {@code Malleolus cavernarum}, common, Acts 0-2): a stooped, long-armed
 * cave dweller, after the knockers miners heard in the rock. It raps three times on the stone and a loose stone
 * drops from the roof above its target ({@link KnockerKnock}); between knocks it comes on and cuffs. The lesson is
 * the cave roof: move on the third knock, hold a shield overhead, or stand under a roof you built.
 *
 * <p>Break its hands ({@link LandfallParts#HANDS}) and it has nothing to knock with. Its grown form, the Pitfiller
 * (bruiser, Acts 1-3), is wave 2.
 */
public class KnockerEntity extends WildBeast {
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private KnockerKnock verb;

    public KnockerEntity(EntityType<? extends KnockerEntity> type, Level level) {
        super(type, level, "knocker", "knock", "drop");
    }

    public static AttributeSupplier.Builder knocker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 2.5)
                .add(Attributes.FOLLOW_RANGE, 20.0);
    }

    KnockerKnock verb() {
        return verb;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return LandfallParts.KNOCKER;
    }

    @Override
    protected void registerGoals() {
        verb = new KnockerKnock(this);
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, verb);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.STONE_HIT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.STONE_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.DEEPSLATE_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.STONE_STEP, 0.15F, 0.8F);
    }
}
