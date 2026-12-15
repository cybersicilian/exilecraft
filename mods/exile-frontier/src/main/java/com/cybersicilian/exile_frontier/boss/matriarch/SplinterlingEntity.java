package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.parts.BodyTurn;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedMob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A splinterling, the Splinter Matriarch's brood (docs/bosses/03-splinter-matriarch.md § Minions): a crystal spider
 * the size of a cat, hatched from her {@link EggSac}s. It scuttles over floor and walls as a vanilla spider climbs,
 * and bites. Its body is monster parts ({@link SplinterlingParts}): pop the glowing crystal on its back and it falls
 * apart at once; each blow on a flank takes off a leg and it limps slower. Her venom and web don't touch it.
 *
 * <p>On a wall its body lies flat to it ({@link BodyTurn}, #2060): pitched up a quarter turn about the line along the
 * wall, so its belly is to the stone and its heading runs up the face, its hitboxes turned the same way. The turn
 * eases on over a few ticks on the client, and its feet plant on the wall ({@code SplinterlingGeoModel}).
 */
public class SplinterlingEntity extends PartedMob implements GeoEntity, BodyTurn {
    /**
     * Bit 1: climbing a wall (vanilla's spider flag, synced so the client climbs too). Bits 2 to 4: the side its box
     * presses on the wall (a horizontal direction's 2D index plus one; 0 none found).
     */
    private static final EntityDataAccessor<Byte> FLAGS = SynchedEntityData.defineId(SplinterlingEntity.class,
            EntityDataSerializers.BYTE);
    private static final byte BITE = 70;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.splinterling.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.splinterling.walk");
    /** How much of its quarter turn onto a wall each client tick eases in. */
    private static final float LEAN_RATE = 0.35F;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Client: how far it has turned onto its wall (0 upright, 1 flat to it), last tick and this, and which wall. */
    private float lean, leanO;
    private Direction leanWall = Direction.NORTH;

    public SplinterlingEntity(EntityType<? extends SplinterlingEntity> type, Level level) {
        super(type, level);
    }

    /** About 5% of an on-band player's health a bite (rung 2, Act 1 gear); 10 health, so one good blow kills it. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10.0)
                .add(Attributes.ARMOR, 2.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 1.5)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return SplinterlingParts.SPEC;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        SplinterlingParts.broken(this, parts(), zone);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ---- climbing, as a vanilla spider ----

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLAGS, (byte) 0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            entityData.set(FLAGS, climbFlags());
            return;
        }
        Direction wall = wall();
        if (wall != null) leanWall = wall;
        leanO = lean;
        lean += ((wall != null ? 1.0F : 0.0F) - lean) * LEAN_RATE;
    }

    private byte climbFlags() {
        if (!horizontalCollision) return 0;
        Direction side = pressedSide();
        return (byte) (1 | (side == null ? 0 : side.get2DDataValue() + 1) << 1);
    }

    /** The side of its box pressed on a wall, the one nearest its heading; null if none (it slid off a corner). */
    @Nullable
    private Direction pressedSide() {
        Vec3 heading = Vec3.directionFromRotation(0.0F, yBodyRot);
        Direction best = null;
        double bestDot = -2.0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level().noCollision(this, getBoundingBox().move(d.getStepX() * 0.05, 0.0, d.getStepZ() * 0.05))) continue;
            double dot = d.getStepX() * heading.x + d.getStepZ() * heading.z;
            if (dot > bestDot) {
                best = d;
                bestDot = dot;
            }
        }
        return best;
    }

    /** The side its box presses on the wall it climbs, or null off a wall. */
    @Nullable
    public Direction wall() {
        byte flags = entityData.get(FLAGS);
        int side = flags >> 1 & 7;
        return (flags & 1) == 0 || side == 0 ? null : Direction.from2DDataValue(side - 1);
    }

    /** How far it is turned onto its wall: eased on the client, all or nothing on the server (its hitboxes). */
    private float leanAt(float partial) {
        if (!level().isClientSide) return wall() != null ? 1.0F : 0.0F;
        return Mth.lerp(partial, leanO, lean);
    }

    /** Nose up a quarter turn about the line along the wall ({@code side} x up): its forward into the wall goes up it. */
    @Override
    public Quaternionf bodyTurn(float partial) {
        float t = leanAt(partial);
        if (t <= 1.0E-3F) return new Quaternionf();
        Direction side = level().isClientSide ? leanWall : wall();
        if (side == null) return new Quaternionf();
        return new Quaternionf().rotationAxis(t * Mth.HALF_PI, -side.getStepZ(), 0.0F, side.getStepX());
    }

    /** Its feet plane on the middle of its box's side against the wall ({@link Surface#footing}). */
    @Override
    public Vec3 bodyFooting(float partial) {
        float t = leanAt(partial);
        if (t <= 1.0E-3F) return Vec3.ZERO;
        Direction side = level().isClientSide ? leanWall : wall();
        if (side == null) return Vec3.ZERO;
        return Surface.footing(side.getOpposite(), getBbWidth(), getBbHeight()).scale(t);
    }

    @Override
    public boolean onClimbable() {
        return (entityData.get(FLAGS) & 1) != 0;
    }

    @Override
    public void makeStuckInBlock(BlockState state, Vec3 motion) {
        if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion);
    }

    /** Her venom puddles and web patches don't touch her own brood. */
    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && !effect.is(MobEffects.MOVEMENT_SLOWDOWN) && super.canBeAffected(effect);
    }

    // ---- its bite and its voice ----

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) level().broadcastEntityEvent(this, BITE);
        return hit;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == BITE) triggerAnim("action", "bite");
        else super.handleEntityEvent(id);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SPIDER_STEP, 0.1F, 1.8F);
    }

    @Override
    public float getVoicePitch() {
        return 1.8F + (random.nextFloat() - 0.5F) * 0.2F;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 3, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        // The snap's chime and slivers: boss_drafts/splinterling.effects.json (#1992).
        controllers.add(BossFx.on(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("bite", RawAnimation.begin().thenPlay("animation.splinterling.bite"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
