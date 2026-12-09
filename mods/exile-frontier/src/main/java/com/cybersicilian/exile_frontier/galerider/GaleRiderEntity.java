package com.cybersicilian.exile_frontier.galerider;

import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A Gale-rider ({@code Procellavis praeceps}, #2702): a storm-riding raptor the size of a dog with a hawk's wingspan
 * twice over. It hunts people who stand in the open, above the treeline or on bare island rock, and stoops on them
 * from high up ({@link GaleDive}): every dive is told by a stall, wings thrown up and a shriek, and comes in a
 * straight line at the spot marked when the tell ends. A roof or a canopy over the target answers it (it won't dive
 * at what it can't see the sky over, and gives up a target that stays under cover); a missed dive leaves it
 * floundering on the ground for archers. Break its wings ({@link GaleRiders#WINGS}) and it can no longer climb high or
 * stoop hard. Lightning does not hurt it. A wild rider ({@link GaleRiderSpawns}) leaves when its storm passes; an
 * invader stays for the night.
 */
public class GaleRiderEntity extends PartedMob implements GeoEntity {
    static final byte TELL = 71, ACT = 72;
    /** How often, in ticks, a wild rider asks whether its storm is still over it. */
    private static final int STORM_CHECK = 100;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Set in {@link #registerGoals}, which the Mob constructor calls: no initializer, so it keeps that value. */
    private GaleDive dive;
    private boolean wild;
    private int leaving;

    public GaleRiderEntity(EntityType<? extends GaleRiderEntity> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    /** Whether {@code who} stands in the open: nothing between them and the sky (a roof or a canopy answers it). */
    public static boolean exposed(LivingEntity who) {
        return who.level().canSeeSky(BlockPos.containing(who.getEyePosition()));
    }

    /** Brought by a storm ({@link GaleRiderSpawns}): it leaves when the storm passes. */
    void markWild() {
        wild = true;
    }

    public boolean wild() {
        return wild;
    }

    /** Its wings are broken: it flies low and stoops at half speed. */
    public boolean grounded() {
        return parts().broken(GaleRiders.WINGS);
    }

    GaleDive dive() {
        return dive;
    }

    /** Plays the tell (server: to everyone watching). */
    void tell() {
        level().broadcastEntityEvent(this, TELL);
    }

    /** Plays the stoop. */
    void act() {
        level().broadcastEntityEvent(this, ACT);
    }

    /** A blow of {@code weight} times its attack damage on {@code victim}, as its own melee. True when it landed. */
    boolean strike(LivingEntity victim, float weight) {
        return victim.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight);
    }

    /** Turns body and head to face {@code at}. */
    void face(Vec3 at) {
        getLookControl().setLookAt(at.x, at.y, at.z);
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** GameTests: its own goals stop, so a test drives its dive alone. */
    void quietForTest() {
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return GaleRiders.PARTS;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        dive = new GaleDive(this);
        goalSelector.addGoal(2, dive);
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false,
                GaleRiderEntity::exposed));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || !wild) return;
        if (leaving > 0) {
            setDeltaMovement(getDeltaMovement().scale(0.5).add(0.0, 0.25, 0.0));
            if (--leaving == 0) discard();
        } else if (tickCount % STORM_CHECK == 0 && !Sky.thunderingAt(level, blockPosition())) {
            leaving = 60; // the storm has passed: it climbs away into the cloud and is gone
            setTarget(null);
        }
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
        // It rides the storm: lightning passes through it.
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Wild", wild);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        wild = tag.getBoolean("Wild");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PHANTOM_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PHANTOM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.3F;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TELL) triggerAnim("action", "mark");
        else if (id == ACT) triggerAnim("action", "stoop");
        else super.handleEntityEvent(id);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String clip = "animation.gale_rider.";
        RawAnimation idle = RawAnimation.begin().thenLoop(clip + "idle"), fly = RawAnimation.begin().thenLoop(clip + "fly");
        controllers.add(new AnimationController<>(this, "move", 3, state -> state.setAndContinue(state.isMoving() ? fly : idle)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("mark", RawAnimation.begin().thenPlay(clip + "mark"))
                .triggerableAnim("stoop", RawAnimation.begin().thenPlay(clip + "stoop")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
