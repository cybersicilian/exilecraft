package com.cybersicilian.exile_frontier.wilds;

import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForgeMod;

/**
 * A tide scuttler (docs/plans/mob-rosters.md; roster.json family {@code tide_scuttler}): a shore crab of the landfall
 * coast, grown bold on wreckage.
 * <ul>
 *   <li><b>Shellpicker</b> ({@code Harpagocancer furax}, swarm, Acts 0-1): goes for goods lying on the ground, not
 *   for the player; lifts one stack and runs for the water with it ({@link ShellpickerSnatch}). Killed first, it
 *   drops what it took. It bites only when struck.</li>
 *   <li><b>Mudback</b> ({@code H. latens}, bruiser, Acts 0-2): lies under sand or clay and heaves up under whoever
 *   walks over it ({@link MudbackBury}); a blow on the mound brings it up early and dazed.</li>
 * </ul>
 * Break its claws ({@link LandfallParts#CLAWS}) and a Shellpicker can lift nothing; a Mudback cannot go under again.
 */
public class ScuttlerEntity extends WildBeast {
    private static final EntityDataAccessor<Boolean> BURIED =
            SynchedEntityData.defineId(ScuttlerEntity.class, EntityDataSerializers.BOOLEAN);
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private Goal verb;

    public ScuttlerEntity(EntityType<? extends ScuttlerEntity> type, Level level) {
        super(type, level, "tide_scuttler", type == LandfallFauna.MUDBACK.get() ? "shiver" : "click",
                type == LandfallFauna.MUDBACK.get() ? "heave" : "lift");
    }

    /** The Shellpicker: hand-sized, frail and quick. */
    public static AttributeSupplier.Builder shellpicker() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 16.0)
                .add(NeoForgeMod.SWIM_SPEED, 1.5);
    }

    /** The Mudback: as wide as a cartwheel, slow, and hard-shelled. */
    public static AttributeSupplier.Builder mudback() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 56.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    public boolean buries() {
        return getType() == LandfallFauna.MUDBACK.get();
    }

    /** Whether it lies under the ground now (synced: the model sinks to its shell top). */
    public boolean buried() {
        return entityData.get(BURIED);
    }

    void setBuried(boolean buried) {
        entityData.set(BURIED, buried);
    }

    Goal verb() {
        return verb;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BURIED, false);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return buries() ? LandfallParts.MUDBACK : LandfallParts.SHELLPICKER;
    }

    @Override
    protected void registerGoals() {
        if (getType() == LandfallFauna.MUDBACK.get()) {
            verb = new MudbackBury(this);
            goalSelector.addGoal(1, verb);
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        } else {
            verb = new ShellpickerSnatch(this);
            goalSelector.addGoal(1, verb);
            // It bites only when cornered: nothing here targets a player who has not struck it.
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        }
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** A blow on the mound brings a buried Mudback up early, and dazed. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && verb instanceof MudbackBury bury) bury.struck();
        return hit;
    }

    /** A crab does not drown, and the sea is where it is going. */
    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return !buried() && super.isPushable();
    }

    /** What it carries off is a player's: it never despawns holding it. */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return getMainHandItem().isEmpty() && super.removeWhenFarAway(distance);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Buried", buried());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setBuried(tag.getBoolean("Buried"));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return buried() ? null : SoundEvents.TURTLE_AMBIENT_LAND;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.TURTLE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.TURTLE_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return buries() ? 0.6F : 1.7F;
    }
}
