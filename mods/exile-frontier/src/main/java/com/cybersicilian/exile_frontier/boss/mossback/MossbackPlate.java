package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile_frontier.boss.BossFx;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Dissonant's rolling plate (docs/bosses/05-mossback-engine.md § Adds, #3100): a shell plate the Engine sheds as its
 * "Thrown gear" begins. It rolls three straight lanes, each told by a 10-tick {@code wobble}, a 20-tick lane of
 * crushed-moss dust and a click, then a tumble at {@link #SPEED} a tick, {@link #HIT} of the burrow's blow to anyone in
 * its 3.25-wide lane. After the third it topples flat as a slab bitten into the tile, which stops the Engine's burrow
 * once (it flips on it, {@link MossbackBurrow}), then cracks and breaks. Killed early, it topples where it stands.
 */
public class MossbackPlate extends Monster implements GeoEntity {
    enum Step { WOBBLE, DUST, ROLL, TOPPLED, CRACKED }

    static final int LANES = 3, WOBBLE = 10, DUST = 20, CRACK = 40, CAP = 2;
    static final double SPEED = 0.7, HALF_WIDTH = 1.625, REACH = 30.0;
    /** Its blow as a share of the burrow's (40%): 15%. */
    static final float HIT = 0.375F;

    private static final EntityDataAccessor<Byte> STEP = SynchedEntityData.defineId(MossbackPlate.class, EntityDataSerializers.BYTE);
    private static final String WOBBLE_CLIP = "wobble", ROLL_CLIP = "roll", TOPPLE_CLIP = "topple", CRACK_CLIP = "crack",
            DEATH_CLIP = "death";
    private static final RawAnimation ROLL_LOOP = RawAnimation.begin().thenLoop(anim(ROLL_CLIP));

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable UUID engineId;
    private int lanes, ticks;
    private Vec3 dir = Vec3.ZERO;
    private double left;
    private final Set<UUID> hit = new HashSet<>();

    public MossbackPlate(EntityType<? extends MossbackPlate> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 32.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    /** The Engine sheds a plate at {@code at}; none while {@link #CAP} of its own still roll or lie whole. */
    static @Nullable MossbackPlate shed(ServerLevel level, MossbackEngineEntity engine, Vec3 at) {
        if (level.getEntitiesOfClass(MossbackPlate.class, engine.getBoundingBox().inflate(64.0),
                p -> p.isAlive() && engine.getUUID().equals(p.engineId)).size() >= CAP) {
            return null;
        }
        MossbackPlate plate = new MossbackPlate(MossbackRegistry.MOSSBACK_PLATE.get(), level);
        plate.engineId = engine.getUUID();
        plate.moveTo(at.x, at.y, at.z, engine.getRandom().nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(plate);
        plate.startLane(level);
        return plate;
    }

    /** GameTests: a plate already lying across the floor at {@code at}, the Engine's. */
    static MossbackPlate laidForTest(ServerLevel level, MossbackEngineEntity engine, Vec3 at) {
        MossbackPlate plate = new MossbackPlate(MossbackRegistry.MOSSBACK_PLATE.get(), level);
        plate.engineId = engine.getUUID();
        plate.lanes = LANES;
        plate.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(plate);
        plate.step(Step.TOPPLED, TOPPLE_CLIP);
        return plate;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STEP, (byte) Step.WOBBLE.ordinal());
    }

    Step step() {
        return Step.values()[entityData.get(STEP)];
    }

    private void step(Step s, @Nullable String clip) {
        entityData.set(STEP, (byte) s.ordinal());
        ticks = 0;
        if (clip != null) triggerAnim("action", clip);
        refreshDimensions();
    }

    /** Whether it lies whole across the floor, still able to stop a burrow. */
    boolean stall() {
        return isAlive() && step() == Step.TOPPLED;
    }

    /** The burrow flipped on it: it cracks, and breaks a moment later. */
    void spend(ServerLevel level) {
        if (step() != Step.TOPPLED) return;
        step(Step.CRACKED, CRACK_CLIP);
        MossbackRig.sound(level, position(), "brake", 2.0F, 1.3F);
    }

    private @Nullable MossbackEngineEntity engine() {
        if (engineId == null || !(level() instanceof ServerLevel level)) return null;
        return level.getEntity(engineId) instanceof MossbackEngineEntity e && e.isAlive() ? e : null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        MossbackEngineEntity engine = engine();
        if (engine == null) {
            discard();
            return;
        }
        setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
        ticks++;
        switch (step()) {
            case WOBBLE -> {
                if (ticks >= WOBBLE) step(Step.DUST, null);
            }
            case DUST -> {
                if (ticks % 4 == 0) dust(level);
                if (ticks >= DUST) {
                    MossbackRig.sound(level, position(), "lock", 1.2F, 1.6F); // the smaller click
                    hit.clear();
                    step(Step.ROLL, null);
                }
            }
            case ROLL -> roll(level, engine);
            case TOPPLED -> {
            }
            case CRACKED -> {
                if (ticks == CRACK) triggerAnim("action", DEATH_CLIP);
                if (ticks >= CRACK + 20) discard();
            }
        }
    }

    /** A new lane, at a player it can reach: wobble, dust, click. */
    private void startLane(ServerLevel level) {
        MossbackEngineEntity engine = engine();
        if (engine == null) return;
        List<Player> players = engine.players(MossbackEngineEntity.PRESENT);
        Vec3 to = players.isEmpty() ? engine.centre() : players.get(getRandom().nextInt(players.size())).position();
        Vec3 flat = new Vec3(to.x - getX(), 0.0, to.z - getZ());
        dir = flat.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : flat.normalize();
        setYRot((float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG)); // its long axis across the lane
        setYBodyRot(getYRot());
        left = REACH;
        for (double d = 1.0; d <= REACH; d += 0.5) {
            Vec3 p = position().add(dir.scale(d));
            BlockPos at = BlockPos.containing(p.x, getY() + 0.5, p.z);
            if (!engine.nearCentre(p, MossbackEngineEntity.WALL) || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                left = Math.max(0.0, d - 1.5);
                break;
            }
        }
        step(Step.WOBBLE, WOBBLE_CLIP);
    }

    private void dust(ServerLevel level) {
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x).scale(HALF_WIDTH);
        for (double d = 0.0; d <= left; d += 1.0) {
            Vec3 p = position().add(dir.scale(d));
            for (Vec3 q : new Vec3[]{p.add(side), p.subtract(side)}) {
                level.sendParticles(MossbackRig.fx(MossbackRig.P_HEAVE), q.x, q.y + 0.1, q.z, 1, 0.05, 0.0, 0.05, 0.0);
            }
        }
    }

    private void roll(ServerLevel level, MossbackEngineEntity engine) {
        double step = Math.min(SPEED, left);
        left -= step;
        Vec3 next = position().add(dir.scale(step));
        setPos(next.x, getY(), next.z);
        if (ticks % 5 == 0) MossbackRig.sound(level, position(), "tunnel", 1.0F, 1.4F);
        for (Player p : engine.players(MossbackEngineEntity.PRESENT)) {
            Vec3 off = p.position().subtract(position());
            double along = off.x * dir.x + off.z * dir.z, side = off.x * dir.z - off.z * dir.x;
            if (hit.contains(p.getUUID()) || Math.abs(along) > 0.9 || Math.abs(side) > HALF_WIDTH || Math.abs(off.y) > 1.5) continue;
            if (engine.strike(p, "mossback_engine_plate", HIT, dir, 1.0)) hit.add(p.getUUID());
        }
        if (left > 1.0E-3) return;
        if (++lanes >= LANES) topple(level);
        else startLane(level);
    }

    private void topple(ServerLevel level) {
        step(Step.TOPPLED, TOPPLE_CLIP);
        MossbackRig.sound(level, position(), "erupt", 1.5F, 1.4F);
        level.sendParticles(MossbackRig.fx(MossbackRig.P_CLOD), getX(), getY() + 0.2, getZ(), 16, 1.5, 0.1, 1.5, 0.1);
    }

    /** Killed before it lies down, it topples where it stands; lying down, nothing but the burrow breaks it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        Step s = step();
        if (s == Step.TOPPLED || s == Step.CRACKED) {
            return source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && super.hurt(source, amount);
        }
        if (amount >= getHealth() && level() instanceof ServerLevel level) {
            setHealth(1.0F);
            topple(level);
            return true;
        }
        return super.hurt(source, amount);
    }

    /** Lying flat it is a slab, 3.5 across and 0.6 high. */
    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        Step s = step();
        return s == Step.TOPPLED || s == Step.CRACKED ? EntityDimensions.scalable(3.5F, 0.6F) : super.getDefaultDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STEP.equals(key)) refreshDimensions();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (engineId != null) tag.putUUID("Engine", engineId);
        tag.putInt("Lanes", lanes);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Engine")) engineId = tag.getUUID("Engine");
        lanes = tag.getInt("Lanes");
        if (lanes >= LANES) entityData.set(STEP, (byte) Step.TOPPLED.ordinal());
        else if (level() instanceof ServerLevel level) startLane(level);
    }

    private static String anim(String clip) {
        return "animation.mossback_plate." + clip;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 0,
                state -> step() == Step.ROLL ? state.setAndContinue(ROLL_LOOP) : PlayState.STOP));
        AnimationController<MossbackPlate> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        action.triggerableAnim(WOBBLE_CLIP, RawAnimation.begin().thenPlay(anim(WOBBLE_CLIP)));
        for (String held : new String[]{TOPPLE_CLIP, CRACK_CLIP, DEATH_CLIP}) {
            action.triggerableAnim(held, RawAnimation.begin().thenPlayAndHold(anim(held)));
        }
        controllers.add(BossFx.on(action)); // the rock, the slam, the seam: boss_drafts/mossback_plate.effects.json (#1992)
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
